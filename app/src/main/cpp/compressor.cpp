#include "compressor.h"
#include <cmath>

namespace rrproeq {

static double dbToGain(double db) { return std::pow(10.0, db / 20.0); }
static double gainToDb(double g) { return 20.0 * std::log10(std::max(g, 1e-9)); }

void Compressor::configure(double sr, double thresholdDb, double ratio,
                           double attackMs, double releaseMs, double makeupGainDb) {
    m_sampleRate = sr;
    m_thresholdDb = thresholdDb;
    m_ratio = ratio;
    m_makeupDb = makeupGainDb;
    const double attackN = attackMs / 1000.0 * sr;
    const double releaseN = releaseMs / 1000.0 * sr;
    m_attackCoeff = attackN > 0 ? std::exp(-1.0 / attackN) : 0.0;
    m_releaseCoeff = releaseN > 0 ? std::exp(-1.0 / releaseN) : 0.0;
}

void Compressor::reset() { m_envelopeDb = -120.0; m_reductionDb = 0.0; }

double Compressor::process(double in) {
    const double levelDb = gainToDb(std::fabs(in));
    const double coeff = levelDb > m_envelopeDb ? m_attackCoeff : m_releaseCoeff;
    m_envelopeDb = coeff * m_envelopeDb + (1.0 - coeff) * levelDb;

    double targetReduction = 0.0;
    if (m_envelopeDb > m_thresholdDb) {
        // feedforward soft-knee sederhana: reduction = (env - threshold) * (1 - 1/ratio)
        targetReduction = (m_envelopeDb - m_thresholdDb) * (1.0 - 1.0 / m_ratio);
    }
    m_reductionDb = targetReduction;
    double gain = dbToGain(-targetReduction + m_makeupDb);
    return in * gain;
}

} // namespace rrproeq
