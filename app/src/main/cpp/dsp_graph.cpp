#include "dsp_graph.h"

#include <jni.h>
#include <cmath>
#include <cstring>

namespace rrproeq {

DspGraph::DspGraph(double sampleRate, int channels)
    : m_sampleRate(sampleRate), m_channels(channels) {
    for (int i = 0; i < 6; ++i) m_bypass[i] = false;
    for (int i = 0; i < 2; ++i) {
        m_comp[i].configure(sampleRate, -24.0, 4.0, 20.0, 250.0, 0.0);
        m_limit[i].configure(sampleRate, -1.0, 60.0, 2.5);
    }
}

void DspGraph::setModuleBypass(int module, bool bypass) {
    if (module >= 0 && module < 6) m_bypass[module] = bypass;
}

void DspGraph::configureEqBand(int index, double freqHz, double gainDb, double q, int type) {
    if (index < 0 || index >= MAX_BANDS) return;
    BandType bt = static_cast<BandType>(type);
    for (int ch = 0; ch < 2; ++ch) {
        Biquad& b = ch == 0 ? m_eqL[index] : m_eqR[index];
        switch (bt) {
            case BandType::Peaking: b.configurePeaking(m_sampleRate, freqHz, gainDb, q); break;
            case BandType::LowShelf: b.configureShelf(m_sampleRate, freqHz, gainDb, q, false); break;
            case BandType::HighShelf: b.configureShelf(m_sampleRate, freqHz, gainDb, q, true); break;
            case BandType::LowPass: b.configurePass(m_sampleRate, freqHz, false); break;
            case BandType::HighPass: b.configurePass(m_sampleRate, freqHz, true); break;
            case BandType::Notch: b.configureNotch(m_sampleRate, freqHz, q); break;
        }
    }
}

void DspGraph::clearEq(int count) {
    for (int i = 0; i < MAX_BANDS; ++i) {
        if (i < count) {
            m_eqL[i].reset();
            m_eqR[i].reset();
            m_eqL[i].configurePeaking(m_sampleRate, 1000.0, 0.0, 1.0);
            m_eqR[i].configurePeaking(m_sampleRate, 1000.0, 0.0, 1.0);
        }
    }
}

void DspGraph::configureCompressor(double thresholdDb, double ratio, double attackMs,
                                   double releaseMs, double makeupDb) {
    for (auto& c : m_comp) c.configure(m_sampleRate, thresholdDb, ratio, attackMs, releaseMs, makeupDb);
}

void DspGraph::configureLimiter(double ceilingDb, double releaseMs, double lookaheadMs) {
    for (auto& l : m_limit) l.configure(m_sampleRate, ceilingDb, releaseMs, lookaheadMs);
}

void DspGraph::configureClarity(double presenceDb, double harmonicAmount, double tiltDb, double /*sr*/) {
    m_presenceDb = presenceDb;
    m_harmonicAmount = harmonicAmount;
    (void)tiltDb; // tilt diimplementasikan via EQ shelf pada lapangan presets
}

// Exciter sederhana: harmonic-order softclipper pada pita presence (highpass 1.5 kHz via dua biquad tak terlihat).
double DspGraph::exciter(double in) {
    if (m_harmonicAmount <= 0.0) return in;
    double driven = std::tanh(in * 3.0) * in * 0.5; // menambah harmonik ganjil
    return in + driven * m_harmonicAmount;
}

void DspGraph::processStereo(float* left, float* right, int frames) {
    double peakL = 1e-9, peakR = 1e-9;
    for (int n = 0; n < frames; ++n) {
        double l = left[n], r = right[n];

        if (!m_bypass[MOD_EQ]) {
            for (int i = 0; i < MAX_BANDS; ++i) {
                l = m_eqL[i].process(l);
                r = m_eqR[i].process(r);
            }
        }
        if (!m_bypass[MOD_CLARITY]) {
            l = exciter(l);
            r = exciter(r);
        }
        if (!m_bypass[MOD_COMP]) {
            l = m_comp[0].process(l);
            r = m_comp[1].process(r);
        }
        if (!m_bypass[MOD_LIMIT]) {
            l = m_limit[0].process(l);
            r = m_limit[1].process(r);
        }

        peakL = std::max(peakL, std::fabs(l));
        peakR = std::max(peakR, std::fabs(r));
        left[n] = static_cast<float>(l);
        right[n] = static_cast<float>(r);
    }
    m_peakDbL = 20.0 * std::log10(peakL);
    m_peakDbR = 20.0 * std::log10(peakR);
}

void DspGraph::readMeters(float out[4]) {
    out[0] = static_cast<float>(m_comp[0].reductionDb());
    out[1] = static_cast<float>(m_limit[0].reductionDb());
    out[2] = static_cast<float>(m_peakDbL);
    out[3] = static_cast<float>(m_peakDbR);
}

} // namespace rrproeq

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeCreate(JNIEnv*, jobject, jint sampleRate, jint channels) {
    auto* graph = new rrproeq::DspGraph(static_cast<double>(sampleRate), channels);
    return reinterpret_cast<jlong>(graph);
}

JNIEXPORT void JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeRelease(JNIEnv*, jobject, jlong handle) {
    delete reinterpret_cast<rrproeq::DspGraph*>(handle);
}

JNIEXPORT void JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeSetBypass(JNIEnv*, jobject, jlong handle, jint module, jboolean bypass) {
    reinterpret_cast<rrproeq::DspGraph*>(handle)->setModuleBypass(module, bypass);
}

JNIEXPORT void JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeConfigureEqBand(JNIEnv*, jobject, jlong handle,
        jint index, jdouble freq, jdouble gainDb, jdouble q, jint type) {
    reinterpret_cast<rrproeq::DspGraph*>(handle)->configureEqBand(index, freq, gainDb, q, type);
}

JNIEXPORT void JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeClearEq(JNIEnv*, jobject, jlong handle, jint count) {
    reinterpret_cast<rrproeq::DspGraph*>(handle)->clearEq(count);
}

JNIEXPORT void JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeConfigureCompressor(JNIEnv*, jobject, jlong handle,
        jdouble threshold, jdouble ratio, jdouble attackMs, jdouble releaseMs, jdouble makeup) {
    reinterpret_cast<rrproeq::DspGraph*>(handle)
        ->configureCompressor(threshold, ratio, attackMs, releaseMs, makeup);
}

JNIEXPORT void JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeConfigureLimiter(JNIEnv*, jobject, jlong handle,
        jdouble ceiling, jdouble releaseMs, jdouble lookaheadMs) {
    reinterpret_cast<rrproeq::DspGraph*>(handle)
        ->configureLimiter(ceiling, releaseMs, lookaheadMs);
}

JNIEXPORT void JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeConfigureClarity(JNIEnv*, jobject, jlong handle,
        jdouble presenceDb, jdouble harmonicAmount, jdouble tiltDb) {
    reinterpret_cast<rrproeq::DspGraph*>(handle)
        ->configureClarity(presenceDb, harmonicAmount, tiltDb, 44100.0);
}

JNIEXPORT jboolean JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeRenderStereo(JNIEnv* env, jobject, jlong handle,
        jfloatArray left, jfloatArray right, jint frames) {
    auto* g = reinterpret_cast<rrproeq::DspGraph*>(handle);
    jfloat* l = env->GetFloatArrayElements(left, nullptr);
    jfloat* r = env->GetFloatArrayElements(right, nullptr);
    g->processStereo(l, r, frames);
    env->ReleaseFloatArrayElements(left, l, 0);
    env->ReleaseFloatArrayElements(right, r, 0);
    return JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_rrpro_eq_audio_NativeDspBridge_nativeReadMeters(JNIEnv* env, jobject, jlong handle, jfloatArray out) {
    auto* g = reinterpret_cast<rrproeq::DspGraph*>(handle);
    float buf[4];
    g->readMeters(buf);
    env->SetFloatArrayRegion(out, 0, 4, buf);
}

} // extern "C"
