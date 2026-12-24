#include "biquad.h"
#include <cmath>

namespace rrproeq {

void Biquad::reset() { z1 = z2 = 0.0; }

void Biquad::normalize() {
    b0 /= a0; b1 /= a0; b2 /= a0; a1 /= a0; a2 /= a0;
}

void Biquad::configurePeaking(double sr, double f0, double gainDb, double q) {
    const double A = std::pow(10.0, gainDb / 40.0);
    const double w0 = 2.0 * M_PI * f0 / sr;
    const double alpha = std::sin(w0) / (2.0 * q);
    const double cw = std::cos(w0);
    b0 = 1.0 + alpha * A;
    b1 = -2.0 * cw;
    b2 = 1.0 - alpha * A;
    a0 = 1.0 + alpha / A;
    a1 = -2.0 * cw;
    a2 = 1.0 - alpha / A;
    normalize();
}

void Biquad::configureShelf(double sr, double f0, double gainDb, double q, bool highShelf) {
    (void)q;
    const double A = std::pow(10.0, gainDb / 40.0);
    const double w0 = 2.0 * M_PI * f0 / sr;
    const double alpha = std::sin(w0) / (2.0 * 0.707);
    const double cw = std::cos(w0);
    if (highShelf) {
        b0 = A * ((A + 1.0) + (A - 1.0) * cw + 2.0 * std::sqrt(A) * alpha);
        b1 = -2.0 * A * ((A - 1.0) + (A + 1.0) * cw);
        b2 = A * ((A + 1.0) + (A - 1.0) * cw - 2.0 * std::sqrt(A) * alpha);
        a0 = (A + 1.0) - (A - 1.0) * cw + 2.0 * std::sqrt(A) * alpha;
        a1 = 2.0 * ((A - 1.0) - (A + 1.0) * cw);
        a2 = (A + 1.0) - (A - 1.0) * cw - 2.0 * std::sqrt(A) * alpha;
    } else {
        b0 = A * ((A + 1.0) - (A - 1.0) * cw + 2.0 * std::sqrt(A) * alpha);
        b1 = 2.0 * A * ((A - 1.0) - (A + 1.0) * cw);
        b2 = A * ((A + 1.0) - (A - 1.0) * cw - 2.0 * std::sqrt(A) * alpha);
        a0 = (A + 1.0) + (A - 1.0) * cw + 2.0 * std::sqrt(A) * alpha;
        a1 = -2.0 * ((A - 1.0) + (A + 1.0) * cw);
        a2 = (A + 1.0) + (A - 1.0) * cw - 2.0 * std::sqrt(A) * alpha;
    }
    normalize();
}

void Biquad::configureNotch(double sr, double f0, double q) {
    const double w0 = 2.0 * M_PI * f0 / sr;
    const double alpha = std::sin(w0) / (2.0 * q);
    const double cw = std::cos(w0);
    b0 = 1.0; b1 = -2.0 * cw; b2 = 1.0;
    a0 = 1.0 + alpha; a1 = -2.0 * cw; a2 = 1.0 - alpha;
    normalize();
}

void Biquad::configurePass(double sr, double f0, bool highPass) {
    const double w0 = 2.0 * M_PI * f0 / sr;
    const double alpha = std::sin(w0) / (2.0 * 0.707);
    const double cw = std::cos(w0);
    if (highPass) { b0 = (1.0 + cw) / 2.0; b1 = -(1.0 + cw); b2 = (1.0 + cw) / 2.0; }
    else          { b0 = (1.0 - cw) / 2.0; b1 = (1.0 - cw);    b2 = (1.0 - cw) / 2.0; }
    a0 = 1.0 + alpha; a1 = -2.0 * cw; a2 = 1.0 - alpha;
    normalize();
}

double Biquad::process(double in) {
    double out = b0 * in + z1;
    z1 = b1 * in - a1 * out + z2;
    z2 = b2 * in - a2 * out;
    return out;
}

} // namespace rrproeq
