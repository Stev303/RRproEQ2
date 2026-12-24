// Rr Pro EQ — lookahead brickwall limiter dengan ring buffer kecil (true-peak approximation).
#pragma once
#include <cstdint>
#include <vector>

namespace rrproeq {

class Limiter {
public:
    void configure(double sampleRate, double ceilingDb, double releaseMs, double lookaheadMs);
    void applyCeiling(double ceilingDb) { m_ceiling = dbToGainLocal(ceilingDb); }
    double process(double in);
    double reductionDb() const { return m_reductionDb; }
    bool clipped() const { return m_clipped; }
    void reset();

private:
    double m_sampleRate = 44100.0;
    double m_ceiling = dbToGainLocal(-1.0);
    double m_releaseCoeff = 0.999;
    int m_lookaheadSamples = 0;
    std::vector<double> m_delay;
    size_t m_pos = 0;
    double m_gain = 1.0;
    double m_reductionDb = 0.0;
    bool m_clipped = false;

    static double dbToGainLocal(double db) { return std::pow(10.0, db / 20.0); }
};

} // namespace rrproeq
