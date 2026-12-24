// Rr Pro EQ — RBJ Audio EQ Cookbook biquad (peaking, shelves, notch, LPF/HPF).
#pragma once
#include <cstdint>

namespace rrproeq {

enum class BandType : int32_t {
    Peaking = 0, LowShelf = 1, HighShelf = 2, LowPass = 3, HighPass = 4, Notch = 5
};

class Biquad {
public:
    void reset();
    void configurePeaking(double sampleRate, double freqHz, double gainDb, double q);
    void configureShelf(double sampleRate, double freqHz, double gainDb, double q, bool highShelf);
    void configureNotch(double sampleRate, double freqHz, double q);
    void configurePass(double sampleRate, double freqHz, bool highPass);
    double process(double in);

private:
    void normalize();
    double b0 = 1.0, b1 = 0.0, b2 = 0.0, a0 = 1.0, a1 = 0.0, a2 = 0.0;
    double z1 = 0.0, z2 = 0.0;
};

} // namespace rrproeq
