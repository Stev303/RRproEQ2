#include "limiter.h"
#include <cmath>
#include <algorithm>

namespace rrproeq {

static double dbToGain(double db) { return std::pow(10.0, db / 20.0); }
static double gainToDb(double g) { return 20.0 * std::log10(std::max(g, 1e-9)); }

void Limiter::configure(double sr, double ceilingDb, double releaseMs, double lookaheadMs) {
    m_sampleRate = sr;
    m_ceiling = dbToGain(ceilingDb);
    const double releaseN = releaseMs / 1000.0 * sr;
    m_releaseCoeff = releaseN > 0 ? std::exp(-1.0 / releaseN) : 0.999;
    m_lookaheadSamples = std::max(1, static_cast<int>(lookaheadMs / 1000.0 * sr));
    m_delay.assign(m_lookaheadSamples, 0.0);
    m_pos = 0;
}

void Limiter::reset() {
    std::fill(m_delay.begin(), m_delay.end(), 0.0);
    m_gain = 1.0; m_reductionDb = 0.0; m_clipped = false;
}

double Limiter::process(double in) {
    // Lookahead sederhana: menyimpan sampel, mengevaluasi puncak di jendela delay.
    m_delay[m_pos] = in;
    size_t idx = m_pos;
    double peak = 0.0;
    for (size_t i = 0; i < m_delay.size(); ++i) {
        peak = std::max(peak, std::fabs(m_delay[(idx + i) % m_delay.size()]));
    }
    m_pos = (m_pos + 1) % m_delay.size();

    double needed = peak > m_ceiling ? m_ceiling / peak : 1.0;
    m_gain = std::min(needed, m_releaseCoeff * m_gain + (1.0 - m_releaseCoeff) * needed);

    double delayed = m_delay[(m_pos) % m_delay.size()];
    double out = delayed * m_gain;
    m_reductionDb = gainToDb(m_gain);
    m_clipped = peak > m_ceiling * 1.001;
    return out;
}

} // namespace rrproeq
