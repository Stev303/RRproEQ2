// Rr Pro EQ — envelope follower + feedforward compressor (per channel).
#pragma once
#include <cstdint>

namespace rrproeq {

class Compressor {
public:
    void configure(double sampleRate, double thresholdDb, double ratio,
                   double attackMs, double releaseMs, double makeupGainDb);
    double process(double in);
    double reductionDb() const { return m_reductionDb; }
    void reset();

private:
    double m_sampleRate = 44100.0;
    double m_thresholdDb = -24.0;
    double m_ratio = 4.0;
    double m_attackCoeff = 0.0;
    double m_releaseCoeff = 0.0;
    double m_makeupDb = 0.0;
    double m_envelopeDb = -120.0;
    double m_reductionDb = 0.0;
};

} // namespace rrproeq
