#pragma once

#include <cmath>
#include <complex>
#include <vector>

namespace audacity_dsp {

constexpr double kPi = 3.14159265358979323846;

enum WindowType {
    WIN_RECTANGULAR = 0,
    WIN_BARTLETT = 1,
    WIN_HAMMING = 2,
    WIN_HANN = 3,
    WIN_BLACKMAN = 4,
    WIN_BLACKMAN_HARRIS = 5,
    WIN_WELCH = 6,
    WIN_GAUSSIAN = 7
};

inline void buildWindow(int n, int windowType, std::vector<float>& out) {
    out.resize(n);
    if (n <= 1) {
        if (n == 1) out[0] = 1.0f;
        return;
    }
    const double N = static_cast<double>(n);
    for (int i = 0; i < n; ++i) {
        double x = static_cast<double>(i);
        double w = 1.0;
        switch (windowType) {
            case WIN_RECTANGULAR:
                w = 1.0;
                break;
            case WIN_BARTLETT:
                w = 1.0 - std::abs((x - 0.5 * (N - 1.0)) / (0.5 * (N - 1.0)));
                break;
            case WIN_HAMMING:
                w = 0.54 - 0.46 * std::cos(2.0 * kPi * x / (N - 1.0));
                break;
            case WIN_HANN:
                w = 0.5 * (1.0 - std::cos(2.0 * kPi * x / (N - 1.0)));
                break;
            case WIN_BLACKMAN:
                w = 0.42 - 0.5 * std::cos(2.0 * kPi * x / (N - 1.0)) +
                    0.08 * std::cos(4.0 * kPi * x / (N - 1.0));
                break;
            case WIN_BLACKMAN_HARRIS:
                w = 0.35875 - 0.48829 * std::cos(2.0 * kPi * x / (N - 1.0)) +
                    0.14128 * std::cos(4.0 * kPi * x / (N - 1.0)) -
                    0.01168 * std::cos(6.0 * kPi * x / (N - 1.0));
                break;
            case WIN_WELCH: {
                double t = (x - 0.5 * (N - 1.0)) / (0.5 * (N - 1.0));
                w = 1.0 - t * t;
                break;
            }
            case WIN_GAUSSIAN: {
                double sigma = 0.4;
                double t = (x - 0.5 * (N - 1.0)) / (sigma * 0.5 * (N - 1.0));
                w = std::exp(-0.5 * t * t);
                break;
            }
            default:
                w = 0.5 * (1.0 - std::cos(2.0 * kPi * x / (N - 1.0)));
                break;
        }
        out[i] = static_cast<float>(w);
    }
}

inline void fftInPlace(std::vector<std::complex<double>>& a, bool inverse) {
    const size_t n = a.size();
    for (size_t i = 1, j = 0; i < n; ++i) {
        size_t bit = n >> 1;
        for (; j & bit; bit >>= 1) {
            j ^= bit;
        }
        j ^= bit;
        if (i < j) {
            std::swap(a[i], a[j]);
        }
    }

    for (size_t len = 2; len <= n; len <<= 1) {
        double ang = 2.0 * kPi / static_cast<double>(len) * (inverse ? 1.0 : -1.0);
        std::complex<double> wlen(std::cos(ang), std::sin(ang));
        for (size_t i = 0; i < n; i += len) {
            std::complex<double> w(1.0, 0.0);
            for (size_t j = 0; j < len / 2; ++j) {
                std::complex<double> u = a[i + j];
                std::complex<double> v = a[i + j + len / 2] * w;
                a[i + j] = u + v;
                a[i + j + len / 2] = u - v;
                w *= wlen;
            }
        }
    }

    if (inverse) {
        for (auto& x : a) {
            x /= static_cast<double>(n);
        }
    }
}

}  // namespace audacity_dsp
