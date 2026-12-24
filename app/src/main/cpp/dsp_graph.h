// Rr Pro EQ — real-time stereo DSP graph: EQ -> Compressor -> Limiter (+ exciter strip).
// Graph ini menjadi target callback Oboe/AudioTrack. Tanpa alokasi heap di jalur proses.
#pragma once
#include "biquad.h"
#include "compressor.h"
#include "limiter.h"
#include <array>
#include <atomic>

namespace rrproeq {

constexpr int MAX_BANDS = 31;
constexpr int MOD_EQ = 0;
constexpr int MOD_COMP = 1;
constexpr int MOD_LIMIT = 2;
constexpr int MOD_CLARITY = 3;
constexpr int MOD_VIRTUAL = 4;
constexpr int MOD_SPATIAL = 5;

class DspGraph {
public:
    DspGraph(double sampleRate, int channels);

    void setModuleBypass(int module, bool bypass);
    void configureEqBand(int index, double freqHz, double gainDb, double q, int type);
    void clearEq(int count);
    void configureCompressor(double thresholdDb, double ratio, double attackMs,
                             double releaseMs, double makeupDb);
    void configureLimiter(double ceilingDb, double releaseMs, double lookaheadMs);
    void configureClarity(double presenceDb, double harmonicAmount, double tiltDb, double sampleRate);

    /** Memproses buffer interleaved-style: dua array float L/R sepanjang frames. */
    void processStereo(float* left, float* right, int frames);

    /** [out] compReductionDb, limiterReductionDb, peakDbL, peakDbR. */
    void readMeters(float out[4]);

private:
    double m_sampleRate;
    int m_channels;
    std::array<Biquad, MAX_BANDS> m_eqL{};
    std::array<Biquad, MAX_BANDS> m_eqR{};
    std::array<Compressor, 2> m_comp{};
    std::array<Limiter, 2> m_limit{};
    std::array<std::atomic<bool>, 6> m_bypass{};
    double m_presenceDb = 0.0;
    double m_harmonicAmount = 0.0;
    double m_peakDbL = -120.0;
    double m_peakDbR = -120.0;

    double exciter(double in);
};

} // namespace rrproeq
