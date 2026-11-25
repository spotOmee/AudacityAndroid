#include <jni.h>
#include <algorithm>
#include <cmath>
#include <complex>
#include <cstdint>
#include <random>
#include <vector>
#include "fft.h"

using namespace audacity_dsp;

namespace {

inline float dbToLinear(float db) {
    return std::pow(10.0f, db / 20.0f);
}

inline float linearToDb(float lin) {
    return 20.0f * std::log10(std::max(lin, 1e-10f));
}

inline float clampSample(float x) {
    return std::max(-1.0f, std::min(1.0f, x));
}

struct Biquad {
    double b0 = 1.0, b1 = 0.0, b2 = 0.0, a1 = 0.0, a2 = 0.0;
    double z1 = 0.0, z2 = 0.0;

    void reset() {
        z1 = 0.0;
        z2 = 0.0;
    }

    float process(float in) {
        double out = b0 * in + z1;
        z1 = b1 * in - a1 * out + z2;
        z2 = b2 * in - a2 * out;
        return static_cast<float>(out);
    }

    void setLowShelf(double sampleRate, double freq, double gainDb, double slope = 0.9) {
        double A = std::pow(10.0, gainDb / 40.0);
        double w0 = 2.0 * kPi * freq / sampleRate;
        double cosw = std::cos(w0);
        double sinw = std::sin(w0);
        double alpha = sinw / 2.0 * std::sqrt((A + 1.0 / A) * (1.0 / slope - 1.0) + 2.0);
        double sqA2 = 2.0 * std::sqrt(A) * alpha;

        double a0 = (A + 1.0) + (A - 1.0) * cosw + sqA2;
        b0 = (A * ((A + 1.0) - (A - 1.0) * cosw + sqA2)) / a0;
        b1 = (2.0 * A * ((A - 1.0) - (A + 1.0) * cosw)) / a0;
        b2 = (A * ((A + 1.0) - (A - 1.0) * cosw - sqA2)) / a0;
        a1 = (-2.0 * ((A - 1.0) + (A + 1.0) * cosw)) / a0;
        a2 = ((A + 1.0) + (A - 1.0) * cosw - sqA2) / a0;
    }

    void setHighShelf(double sampleRate, double freq, double gainDb, double slope = 0.9) {
        double A = std::pow(10.0, gainDb / 40.0);
        double w0 = 2.0 * kPi * freq / sampleRate;
        double cosw = std::cos(w0);
        double sinw = std::sin(w0);
        double alpha = sinw / 2.0 * std::sqrt((A + 1.0 / A) * (1.0 / slope - 1.0) + 2.0);
        double sqA2 = 2.0 * std::sqrt(A) * alpha;

        double a0 = (A + 1.0) - (A - 1.0) * cosw + sqA2;
        b0 = (A * ((A + 1.0) + (A - 1.0) * cosw + sqA2)) / a0;
        b1 = (-2.0 * A * ((A - 1.0) + (A + 1.0) * cosw)) / a0;
        b2 = (A * ((A + 1.0) + (A - 1.0) * cosw - sqA2)) / a0;
        a1 = (2.0 * ((A - 1.0) - (A + 1.0) * cosw)) / a0;
        a2 = ((A + 1.0) - (A - 1.0) * cosw - sqA2) / a0;
    }

    void setPeakingEQ(double sampleRate, double freq, double q, double gainDb) {
        double A = std::pow(10.0, gainDb / 40.0);
        double w0 = 2.0 * kPi * freq / sampleRate;
        double cosw = std::cos(w0);
        double alpha = std::sin(w0) / (2.0 * std::max(0.1, q));

        double a0 = 1.0 + alpha / A;
        b0 = (1.0 + alpha * A) / a0;
        b1 = (-2.0 * cosw) / a0;
        b2 = (1.0 - alpha * A) / a0;
        a1 = (-2.0 * cosw) / a0;
        a2 = (1.0 - alpha / A) / a0;
    }
};

}  // namespace

extern "C" {

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_computePeaks(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint startIdx, jint endIdx, jint numBuckets) {
    if (!samplesArr || numBuckets <= 0) return env->NewFloatArray(0);
    jsize totalLen = env->GetArrayLength(samplesArr);
    int s = std::max(0, std::min(static_cast<int>(totalLen), static_cast<int>(startIdx)));
    int e = std::max(s, std::min(static_cast<int>(totalLen), static_cast<int>(endIdx)));
    int span = e - s;
    std::vector<float> out(numBuckets * 3, 0.0f);
    if (span <= 0) {
        jfloatArray res = env->NewFloatArray(out.size());
        env->SetFloatArrayRegion(res, 0, out.size(), out.data());
        return res;
    }
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    double step = static_cast<double>(span) / static_cast<double>(numBuckets);
    for (int b = 0; b < numBuckets; ++b) {
        int bStart = s + static_cast<int>(b * step);
        int bEnd = s + static_cast<int>((b + 1) * step);
        if (bEnd <= bStart) bEnd = bStart + 1;
        bStart = std::min(bStart, e - 1);
        bEnd = std::min(bEnd, e);
        float minV = samples[bStart];
        float maxV = samples[bStart];
        double sumSq = 0.0;
        int count = bEnd - bStart;
        int stride = std::max(1, count / 64);
        int counted = 0;
        for (int i = bStart; i < bEnd; i += stride) {
            float v = samples[i];
            if (v < minV) minV = v;
            if (v > maxV) maxV = v;
            sumSq += static_cast<double>(v) * static_cast<double>(v);
            ++counted;
        }
        float rms = static_cast<float>(std::sqrt(sumSq / std::max(1, counted)));
        out[b * 3] = minV;
        out[b * 3 + 1] = maxV;
        out[b * 3 + 2] = rms;
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, JNI_ABORT);
    jfloatArray res = env->NewFloatArray(out.size());
    env->SetFloatArrayRegion(res, 0, out.size(), out.data());
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_computeSpectrogram(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint startIdx, jint endIdx,
        jint cols, jint fftSize, jint windowType) {
    if (!samplesArr || cols <= 0 || fftSize < 32) return env->NewFloatArray(0);
    int nFft = 1;
    while (nFft < fftSize && nFft < 8192) nFft <<= 1;
    int bins = nFft / 2;

    jsize totalLen = env->GetArrayLength(samplesArr);
    int s = std::max(0, std::min(static_cast<int>(totalLen), static_cast<int>(startIdx)));
    int e = std::max(s, std::min(static_cast<int>(totalLen), static_cast<int>(endIdx)));
    int span = e - s;
    std::vector<float> out(cols * bins, -120.0f);
    if (span <= 0) {
        jfloatArray res = env->NewFloatArray(out.size());
        env->SetFloatArrayRegion(res, 0, out.size(), out.data());
        return res;
    }

    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    std::vector<float> win;
    buildWindow(nFft, windowType, win);
    double winSum = 0.0;
    for (float w : win) winSum += w;
    if (winSum < 1e-6) winSum = 1.0;

    std::vector<std::complex<double>> buf(nFft);
    double step = static_cast<double>(span) / static_cast<double>(cols);

    for (int c = 0; c < cols; ++c) {
        int center = s + static_cast<int>((c + 0.5) * step);
        int winStart = center - nFft / 2;
        for (int i = 0; i < nFft; ++i) {
            int idx = winStart + i;
            double v = (idx >= 0 && idx < totalLen) ? static_cast<double>(samples[idx]) : 0.0;
            buf[i] = std::complex<double>(v * win[i], 0.0);
        }
        fftInPlace(buf, false);
        for (int b = 0; b < bins; ++b) {
            double mag = std::abs(buf[b]) / (winSum * 0.5);
            out[c * bins + b] = linearToDb(static_cast<float>(mag));
        }
    }

    env->ReleaseFloatArrayElements(samplesArr, samples, JNI_ABORT);
    jfloatArray res = env->NewFloatArray(out.size());
    env->SetFloatArrayRegion(res, 0, out.size(), out.data());
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_plotSpectrum(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint fftSize, jint windowType) {
    if (!samplesArr || fftSize < 64) return env->NewFloatArray(0);
    int nFft = 1;
    while (nFft < fftSize && nFft < 32768) nFft <<= 1;
    int bins = nFft / 2;
    jsize totalLen = env->GetArrayLength(samplesArr);
    std::vector<float> avg(bins, 0.0f);
    if (totalLen <= 0) {
        jfloatArray res = env->NewFloatArray(bins);
        env->SetFloatArrayRegion(res, 0, bins, avg.data());
        return res;
    }

    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    std::vector<float> win;
    buildWindow(nFft, windowType, win);
    double winSum = 0.0;
    for (float w : win) winSum += w;
    if (winSum < 1e-6) winSum = 1.0;

    std::vector<std::complex<double>> buf(nFft);
    int hop = std::max(1, nFft / 2);
    int frames = 0;
    for (int pos = 0; pos < totalLen; pos += hop) {
        for (int i = 0; i < nFft; ++i) {
            int idx = pos + i;
            double v = (idx < totalLen) ? static_cast<double>(samples[idx]) : 0.0;
            buf[i] = std::complex<double>(v * win[i], 0.0);
        }
        fftInPlace(buf, false);
        for (int b = 0; b < bins; ++b) {
            double mag = std::abs(buf[b]) / (winSum * 0.5);
            avg[b] += static_cast<float>(mag * mag);
        }
        ++frames;
        if (frames >= 128) break;
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, JNI_ABORT);

    for (int b = 0; b < bins; ++b) {
        float rmsMag = std::sqrt(avg[b] / std::max(1, frames));
        avg[b] = linearToDb(rmsMag);
    }

    jfloatArray res = env->NewFloatArray(bins);
    env->SetFloatArrayRegion(res, 0, bins, avg.data());
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_extractNoiseProfile(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint fftSize) {
    int nFft = 2048;
    if (fftSize >= 256 && fftSize <= 8192) nFft = fftSize;
    int bins = nFft / 2 + 1;
    std::vector<float> profile(bins, 0.0f);
    if (!samplesArr) {
        jfloatArray res = env->NewFloatArray(bins);
        env->SetFloatArrayRegion(res, 0, bins, profile.data());
        return res;
    }
    jsize totalLen = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    std::vector<float> win;
    buildWindow(nFft, WIN_HANN, win);
    std::vector<std::complex<double>> buf(nFft);
    int hop = nFft / 2;
    int frames = 0;
    for (int pos = 0; pos + nFft <= totalLen; pos += hop) {
        for (int i = 0; i < nFft; ++i) {
            buf[i] = std::complex<double>(samples[pos + i] * win[i], 0.0);
        }
        fftInPlace(buf, false);
        for (int b = 0; b < bins; ++b) {
            float m = static_cast<float>(std::abs(buf[b]));
            profile[b] += m;
        }
        ++frames;
    }
    if (frames == 0 && totalLen > 0) {
        for (int i = 0; i < nFft; ++i) {
            double v = (i < totalLen) ? samples[i] : 0.0;
            buf[i] = std::complex<double>(v * win[i], 0.0);
        }
        fftInPlace(buf, false);
        for (int b = 0; b < bins; ++b) {
            profile[b] = static_cast<float>(std::abs(buf[b]));
        }
        frames = 1;
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, JNI_ABORT);
    for (int b = 0; b < bins; ++b) {
        profile[b] /= std::max(1, frames);
    }
    jfloatArray res = env->NewFloatArray(bins);
    env->SetFloatArrayRegion(res, 0, bins, profile.data());
    return res;
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyNoiseReduction(
        JNIEnv* env, jobject, jfloatArray samplesArr, jfloatArray profileArr,
        jfloat reductionDb, jfloat sensitivity, jint smoothingBands) {
    if (!samplesArr || !profileArr) return;
    jsize len = env->GetArrayLength(samplesArr);
    jsize profLen = env->GetArrayLength(profileArr);
    int nFft = (profLen - 1) * 2;
    if (nFft < 256 || len <= 0) return;

    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    jfloat* profile = env->GetFloatArrayElements(profileArr, nullptr);

    std::vector<float> win;
    buildWindow(nFft, WIN_HANN, win);
    int hop = nFft / 2;
    std::vector<float> output(len, 0.0f);
    std::vector<float> norm(len, 0.0f);
    std::vector<std::complex<double>> buf(nFft);

    float atten = dbToLinear(-std::abs(reductionDb));
    float sensScale = std::pow(10.0f, (sensitivity - 6.0f) * 0.1f) * 1.8f;
    std::vector<float> gains(profLen, 1.0f);

    for (int pos = 0; pos < len; pos += hop) {
        for (int i = 0; i < nFft; ++i) {
            int idx = pos + i;
            double v = (idx < len) ? samples[idx] : 0.0;
            buf[i] = std::complex<double>(v * win[i], 0.0);
        }
        fftInPlace(buf, false);

        for (int b = 0; b < profLen; ++b) {
            float mag = static_cast<float>(std::abs(buf[b]));
            float thresh = profile[b] * sensScale;
            if (mag < thresh) {
                float ratio = mag / std::max(thresh, 1e-8f);
                gains[b] = atten + (1.0f - atten) * (ratio * ratio * 0.25f);
            } else {
                gains[b] = 1.0f;
            }
        }

        if (smoothingBands > 0) {
            std::vector<float> smoothed = gains;
            for (int b = 0; b < profLen; ++b) {
                float sum = 0.0f;
                int cnt = 0;
                for (int k = -smoothingBands; k <= smoothingBands; ++k) {
                    int idx = b + k;
                    if (idx >= 0 && idx < profLen) {
                        sum += gains[idx];
                        ++cnt;
                    }
                }
                smoothed[b] = sum / std::max(1, cnt);
            }
            gains.swap(smoothed);
        }

        buf[0] *= gains[0];
        if (nFft % 2 == 0) buf[nFft / 2] *= gains[profLen - 1];
        for (int b = 1; b < nFft / 2; ++b) {
            float g = gains[b];
            buf[b] *= g;
            buf[nFft - b] *= g;
        }

        fftInPlace(buf, true);
        for (int i = 0; i < nFft; ++i) {
            int idx = pos + i;
            if (idx < len) {
                output[idx] += static_cast<float>(buf[i].real()) * win[i];
                norm[idx] += win[i] * win[i];
            }
        }
    }

    for (int i = 0; i < len; ++i) {
        samples[i] = (norm[i] > 1e-6f) ? (output[i] / norm[i]) : samples[i];
    }

    env->ReleaseFloatArrayElements(profileArr, profile, JNI_ABORT);
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_generateToneOrChirp(
        JNIEnv* env, jobject, jint numSamples, jint sampleRate, jint waveform,
        jdouble startFreq, jdouble endFreq, jfloat startAmp, jfloat endAmp, jboolean logInterp) {
    if (numSamples <= 0 || sampleRate <= 0) return env->NewFloatArray(0);
    std::vector<float> out(numSamples);
    double phase = 0.0;
    double safeStartF = std::max(1.0, startFreq);
    double safeEndF = std::max(1.0, endFreq);

    for (int i = 0; i < numSamples; ++i) {
        double t = (numSamples > 1) ? static_cast<double>(i) / (numSamples - 1) : 0.0;
        double freq = logInterp
                ? safeStartF * std::pow(safeEndF / safeStartF, t)
                : safeStartF + (safeEndF - safeStartF) * t;
        float amp = startAmp + (endAmp - startAmp) * static_cast<float>(t);
        double normPhase = std::fmod(phase, 1.0);
        if (normPhase < 0.0) normPhase += 1.0;

        float val = 0.0f;
        switch (waveform) {
            case 0: // Sine
                val = static_cast<float>(std::sin(2.0 * kPi * normPhase));
                break;
            case 1: // Square
                val = (normPhase < 0.5) ? 1.0f : -1.0f;
                break;
            case 2: // Sawtooth
                val = static_cast<float>(2.0 * normPhase - 1.0);
                break;
            case 3: { // Square (no alias - additive harmonics up to Nyquist)
                double sum = 0.0;
                int maxH = static_cast<int>((sampleRate * 0.45) / std::max(1.0, freq));
                maxH = std::min(maxH, 31);
                for (int h = 1; h <= maxH; h += 2) {
                    sum += std::sin(2.0 * kPi * h * normPhase) / h;
                }
                val = static_cast<float>((4.0 / kPi) * sum);
                break;
            }
            case 4: // Triangle
                val = static_cast<float>(1.0 - 4.0 * std::abs(std::round(normPhase - 0.25) - (normPhase - 0.25)));
                break;
            default:
                val = static_cast<float>(std::sin(2.0 * kPi * normPhase));
                break;
        }
        out[i] = clampSample(val * amp);
        phase += freq / static_cast<double>(sampleRate);
    }

    jfloatArray res = env->NewFloatArray(numSamples);
    env->SetFloatArrayRegion(res, 0, numSamples, out.data());
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_generateNoise(
        JNIEnv* env, jobject, jint numSamples, jint noiseType, jfloat amplitude) {
    if (numSamples <= 0) return env->NewFloatArray(0);
    std::vector<float> out(numSamples);
    std::mt19937 rng(42);
    std::uniform_real_distribution<float> dist(-1.0f, 1.0f);

    double b0 = 0, b1 = 0, b2 = 0, b3 = 0, b4 = 0, b5 = 0, b6 = 0;
    double brown = 0;

    for (int i = 0; i < numSamples; ++i) {
        float w = dist(rng);
        float s = w;
        if (noiseType == 1) { // Pink (Paul Kellet)
            b0 = 0.99886 * b0 + w * 0.0555179;
            b1 = 0.99332 * b1 + w * 0.0750759;
            b2 = 0.96900 * b2 + w * 0.1538520;
            b3 = 0.86650 * b3 + w * 0.3104856;
            b4 = 0.55000 * b4 + w * 0.5329522;
            b5 = -0.7616 * b5 - w * 0.0168980;
            s = static_cast<float>((b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362) * 0.11);
            b6 = w * 0.115926;
        } else if (noiseType == 2) { // Brownian
            brown = (brown + 0.02 * w) / 1.02;
            s = static_cast<float>(brown * 3.5);
        }
        out[i] = clampSample(s * amplitude);
    }

    jfloatArray res = env->NewFloatArray(numSamples);
    env->SetFloatArrayRegion(res, 0, numSamples, out.data());
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_generateRhythmTrack(
        JNIEnv* env, jobject, jint sampleRate, jdouble bpm, jint beatsPerBar,
        jint numBars, jint accentMidi, jint regularMidi) {
    if (sampleRate <= 0 || bpm <= 0 || beatsPerBar <= 0 || numBars <= 0) {
        return env->NewFloatArray(0);
    }
    double beatSec = 60.0 / bpm;
    int totalBeats = beatsPerBar * numBars;
    int totalSamples = static_cast<int>(totalBeats * beatSec * sampleRate);
    std::vector<float> out(totalSamples, 0.0f);

    auto midiToHz = [](int midi) {
        return 440.0 * std::pow(2.0, (midi - 69) / 12.0);
    };
    double accentHz = midiToHz(accentMidi);
    double regHz = midiToHz(regularMidi);
    int tickLen = static_cast<int>(0.025 * sampleRate);

    for (int beat = 0; beat < totalBeats; ++beat) {
        int start = static_cast<int>(beat * beatSec * sampleRate);
        double freq = (beat % beatsPerBar == 0) ? accentHz : regHz;
        float amp = (beat % beatsPerBar == 0) ? 0.85f : 0.55f;
        for (int i = 0; i < tickLen && (start + i) < totalSamples; ++i) {
            double envVal = std::exp(-6.0 * i / static_cast<double>(tickLen));
            out[start + i] = static_cast<float>(amp * envVal * std::sin(2.0 * kPi * freq * i / sampleRate));
        }
    }

    jfloatArray res = env->NewFloatArray(totalSamples);
    env->SetFloatArrayRegion(res, 0, totalSamples, out.data());
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_generatePluck(
        JNIEnv* env, jobject, jint numSamples, jint sampleRate, jdouble freqHz) {
    if (numSamples <= 0 || sampleRate <= 0 || freqHz <= 1.0) return env->NewFloatArray(0);
    int delayLen = std::max(2, static_cast<int>(sampleRate / freqHz));
    std::vector<float> ring(delayLen);
    std::mt19937 rng(1337);
    std::uniform_real_distribution<float> dist(-0.8f, 0.8f);
    for (int i = 0; i < delayLen; ++i) ring[i] = dist(rng);

    std::vector<float> out(numSamples);
    int idx = 0;
    for (int i = 0; i < numSamples; ++i) {
        int next = (idx + 1) % delayLen;
        float val = ring[idx];
        out[i] = val;
        ring[idx] = 0.996f * 0.5f * (ring[idx] + ring[next]);
        idx = next;
    }

    jfloatArray res = env->NewFloatArray(numSamples);
    env->SetFloatArrayRegion(res, 0, numSamples, out.data());
    return res;
}

JNIEXPORT jfloat JNICALL
Java_com_audacityandroid_dsp_NativeDsp_findPeakDb(JNIEnv* env, jobject, jfloatArray samplesArr) {
    if (!samplesArr) return -120.0f;
    jsize len = env->GetArrayLength(samplesArr);
    if (len <= 0) return -120.0f;
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    float peak = 0.0f;
    for (int i = 0; i < len; ++i) {
        float a = std::abs(samples[i]);
        if (a > peak) peak = a;
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, JNI_ABORT);
    return linearToDb(peak);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyAmplify(
        JNIEnv* env, jobject, jfloatArray samplesArr, jfloat gainDb, jboolean allowClipping) {
    if (!samplesArr) return;
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    float gain = dbToLinear(gainDb);
    for (int i = 0; i < len; ++i) {
        float v = samples[i] * gain;
        samples[i] = allowClipping ? v : clampSample(v);
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyNormalize(
        JNIEnv* env, jobject, jfloatArray samplesArr, jfloat targetPeakDb, jboolean removeDc) {
    if (!samplesArr) return;
    jsize len = env->GetArrayLength(samplesArr);
    if (len <= 0) return;
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    double mean = 0.0;
    if (removeDc) {
        for (int i = 0; i < len; ++i) mean += samples[i];
        mean /= len;
    }
    float peak = 0.0f;
    for (int i = 0; i < len; ++i) {
        float v = static_cast<float>(samples[i] - mean);
        samples[i] = v;
        float a = std::abs(v);
        if (a > peak) peak = a;
    }
    if (peak > 1e-8f) {
        float targetLin = dbToLinear(targetPeakDb);
        float scale = targetLin / peak;
        for (int i = 0; i < len; ++i) {
            samples[i] *= scale;
        }
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyCompressor(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint sampleRate,
        jfloat thresholdDb, jfloat noiseFloorDb, jfloat ratio,
        jfloat attackSec, jfloat releaseSec, jboolean makeupGain) {
    if (!samplesArr || sampleRate <= 0) return;
    jsize len = env->GetArrayLength(samplesArr);
    if (len <= 0) return;
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    float atkCoeff = std::exp(-1.0f / std::max(1.0f, attackSec * sampleRate));
    float relCoeff = std::exp(-1.0f / std::max(1.0f, releaseSec * sampleRate));
    float envDb = -100.0f;

    float safeRatio = std::max(1.0f, ratio);
    float makeupDb = makeupGain ? std::max(0.0f, -thresholdDb * (1.0f - 1.0f / safeRatio) * 0.5f) : 0.0f;
    float makeupLin = dbToLinear(makeupDb);

    for (int i = 0; i < len; ++i) {
        float inDb = linearToDb(std::abs(samples[i]));
        if (inDb > envDb) {
            envDb = atkCoeff * envDb + (1.0f - atkCoeff) * inDb;
        } else {
            envDb = relCoeff * envDb + (1.0f - relCoeff) * inDb;
        }
        float gainDb = 0.0f;
        if (envDb > thresholdDb && envDb > noiseFloorDb) {
            gainDb = (thresholdDb - envDb) * (1.0f - 1.0f / safeRatio);
        }
        samples[i] = clampSample(samples[i] * dbToLinear(gainDb) * makeupLin);
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyLimiter(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint mode, jfloat thresholdDb, jfloat makeupDb) {
    if (!samplesArr) return;
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    float thresh = dbToLinear(thresholdDb);
    float makeup = dbToLinear(makeupDb);
    for (int i = 0; i < len; ++i) {
        float x = samples[i];
        float ax = std::abs(x);
        float out = x;
        if (ax > thresh) {
            float sign = (x >= 0.0f) ? 1.0f : -1.0f;
            if (mode == 0) { // Soft limit
                float over = (ax - thresh) / std::max(1e-5f, 1.0f - thresh);
                out = sign * (thresh + (1.0f - thresh) * std::tanh(over));
            } else { // Hard limit / clip
                out = sign * thresh;
            }
        }
        samples[i] = clampSample(out * makeup);
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyBassTreble(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint sampleRate,
        jfloat bassDb, jfloat trebleDb, jfloat levelDb) {
    if (!samplesArr || sampleRate <= 0) return;
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    Biquad lowShelf, highShelf;
    lowShelf.setLowShelf(sampleRate, 250.0, bassDb);
    highShelf.setHighShelf(sampleRate, 4000.0, trebleDb);
    float level = dbToLinear(levelDb);

    for (int i = 0; i < len; ++i) {
        float v = lowShelf.process(samples[i]);
        v = highShelf.process(v);
        samples[i] = clampSample(v * level);
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyGraphicEq(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint sampleRate, jfloatArray bandGainsDb) {
    if (!samplesArr || !bandGainsDb || sampleRate <= 0) return;
    jsize len = env->GetArrayLength(samplesArr);
    jsize numBands = env->GetArrayLength(bandGainsDb);
    jfloat* gains = env->GetFloatArrayElements(bandGainsDb, nullptr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    static const double freqs[10] = {31.5, 63.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0};
    int activeCount = std::min(10, static_cast<int>(numBands));
    std::vector<Biquad> filters(activeCount);
    for (int b = 0; b < activeCount; ++b) {
        filters[b].setPeakingEQ(sampleRate, std::min(freqs[b], sampleRate * 0.45), 1.4, gains[b]);
    }
    for (int i = 0; i < len; ++i) {
        float v = samples[i];
        for (int b = 0; b < activeCount; ++b) {
            if (std::abs(gains[b]) > 0.05f) {
                v = filters[b].process(v);
            }
        }
        samples[i] = clampSample(v);
    }
    env->ReleaseFloatArrayElements(bandGainsDb, gains, JNI_ABORT);
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyEcho(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint sampleRate,
        jfloat delaySec, jfloat decay) {
    if (!samplesArr || sampleRate <= 0) return;
    jsize len = env->GetArrayLength(samplesArr);
    int delaySamples = std::max(1, static_cast<int>(delaySec * sampleRate));
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    std::vector<float> buf(delaySamples, 0.0f);
    int idx = 0;
    for (int i = 0; i < len; ++i) {
        float delayed = buf[idx];
        float out = samples[i] + delayed * decay;
        buf[idx] = out;
        samples[i] = clampSample(out);
        idx = (idx + 1) % delaySamples;
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyReverb(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint sampleRate,
        jfloat roomSizePct, jfloat preDelayMs, jfloat dampingPct,
        jfloat wetDb, jfloat dryDb) {
    if (!samplesArr || sampleRate <= 0) return;
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    const int combBase[4] = {1116, 1188, 1277, 1356};
    const int apBase[2] = {556, 441};
    double scale = sampleRate / 44100.0 * (0.5 + 0.8 * (roomSizePct / 100.0));
    float feedback = 0.65f + 0.28f * (roomSizePct / 100.0f);
    float damp = 0.1f + 0.7f * (dampingPct / 100.0f);

    std::vector<std::vector<float>> combs(4);
    std::vector<int> combIdx(4, 0);
    std::vector<float> combState(4, 0.0f);
    for (int c = 0; c < 4; ++c) {
        combs[c].assign(std::max(16, static_cast<int>(combBase[c] * scale)), 0.0f);
    }

    std::vector<std::vector<float>> allpass(2);
    std::vector<int> apIdx(2, 0);
    for (int a = 0; a < 2; ++a) {
        allpass[a].assign(std::max(16, static_cast<int>(apBase[a] * (sampleRate / 44100.0))), 0.0f);
    }

    int preLen = std::max(1, static_cast<int>((preDelayMs / 1000.0f) * sampleRate));
    std::vector<float> preBuf(preLen, 0.0f);
    int preIdx = 0;

    float wetGain = dbToLinear(wetDb) * 0.25f;
    float dryGain = dbToLinear(dryDb);

    for (int i = 0; i < len; ++i) {
        float dry = samples[i];
        float pre = preBuf[preIdx];
        preBuf[preIdx] = dry;
        preIdx = (preIdx + 1) % preLen;

        float sum = 0.0f;
        for (int c = 0; c < 4; ++c) {
            auto& buf = combs[c];
            int idx = combIdx[c];
            float out = buf[idx];
            combState[c] = out * (1.0f - damp) + combState[c] * damp;
            buf[idx] = pre + combState[c] * feedback;
            combIdx[c] = (idx + 1) % static_cast<int>(buf.size());
            sum += out;
        }

        float ap = sum;
        for (int a = 0; a < 2; ++a) {
            auto& buf = allpass[a];
            int idx = apIdx[a];
            float bufOut = buf[idx];
            float out = -ap + bufOut;
            buf[idx] = ap + bufOut * 0.5f;
            apIdx[a] = (idx + 1) % static_cast<int>(buf.size());
            ap = out;
        }

        samples[i] = clampSample(dry * dryGain + ap * wetGain);
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyPhaser(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint sampleRate,
        jint stages, jfloat dryWet, jfloat lfoFreq, jfloat depth, jfloat feedbackPct) {
    if (!samplesArr || sampleRate <= 0) return;
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    int nStages = std::max(2, std::min(12, static_cast<int>(stages)));
    std::vector<float> apState(nStages, 0.0f);
    float fb = std::max(-0.95f, std::min(0.95f, feedbackPct / 100.0f));
    float lastOut = 0.0f;
    double phase = 0.0;
    double step = 2.0 * kPi * lfoFreq / sampleRate;

    for (int i = 0; i < len; ++i) {
        float lfo = 0.5f + 0.5f * static_cast<float>(std::sin(phase));
        phase += step;
        float minF = 300.0f;
        float maxF = 300.0f + 3500.0f * depth;
        float sweepF = minF + (maxF - minF) * lfo;
        float a1 = (1.0f - static_cast<float>(std::tan(kPi * sweepF / sampleRate))) /
                   (1.0f + static_cast<float>(std::tan(kPi * sweepF / sampleRate)));

        float in = samples[i] + lastOut * fb;
        float x = in;
        for (int s = 0; s < nStages; ++s) {
            float y = -a1 * x + apState[s];
            apState[s] = x + a1 * y;
            x = y;
        }
        lastOut = x;
        samples[i] = clampSample(samples[i] * (1.0f - dryWet * 0.5f) + x * (dryWet * 0.5f));
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyWahwah(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint sampleRate,
        jfloat lfoFreq, jfloat depthPct, jfloat resonance, jfloat freqOffsetPct) {
    if (!samplesArr || sampleRate <= 0) return;
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    double phase = 0.0;
    double step = 2.0 * kPi * lfoFreq / sampleRate;
    float q = std::max(0.5f, resonance);
    float depth = depthPct / 100.0f;
    float offset = freqOffsetPct / 100.0f;
    double z1 = 0.0, z2 = 0.0;

    for (int i = 0; i < len; ++i) {
        float lfo = 0.5f * (1.0f + static_cast<float>(std::sin(phase)));
        phase += step;
        double f = 350.0 + offset * 600.0 + depth * 2200.0 * lfo;
        double w0 = 2.0 * kPi * std::min(f, sampleRate * 0.4) / sampleRate;
        double alpha = std::sin(w0) / (2.0 * q);
        double cosw = std::cos(w0);
        double a0 = 1.0 + alpha;
        double b0 = alpha / a0;
        double b2 = -alpha / a0;
        double a1 = (-2.0 * cosw) / a0;
        double a2 = (1.0 - alpha) / a0;

        double in = samples[i];
        double out = b0 * in + z1;
        z1 = -a1 * out + z2;
        z2 = b2 * in - a2 * out;
        samples[i] = clampSample(static_cast<float>(out * 1.4));
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyDistortion(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint type, jfloat drive, jfloat makeupDb) {
    if (!samplesArr) return;
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    float gain = 1.0f + drive * 15.0f;
    float makeup = dbToLinear(makeupDb);
    for (int i = 0; i < len; ++i) {
        float x = samples[i] * gain;
        float out = x;
        switch (type) {
            case 0: // Hard clipping
                out = clampSample(x);
                break;
            case 1: // Soft clipping (tanh)
                out = std::tanh(x);
                break;
            case 2: // Soft overdrive
                out = x / (1.0f + std::abs(x));
                break;
            default:
                out = std::tanh(x);
                break;
        }
        samples[i] = clampSample(out * makeup);
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyFade(
        JNIEnv* env, jobject, jfloatArray samplesArr, jboolean fadeIn) {
    if (!samplesArr) return;
    jsize len = env->GetArrayLength(samplesArr);
    if (len <= 1) return;
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    for (int i = 0; i < len; ++i) {
        float t = static_cast<float>(i) / static_cast<float>(len - 1);
        samples[i] *= fadeIn ? t : (1.0f - t);
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyInvert(JNIEnv* env, jobject, jfloatArray samplesArr) {
    if (!samplesArr) return;
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    for (int i = 0; i < len; ++i) samples[i] = -samples[i];
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyReverse(JNIEnv* env, jobject, jfloatArray samplesArr) {
    if (!samplesArr) return;
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    std::reverse(samples, samples + len);
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_resampleLinear(
        JNIEnv* env, jobject, jfloatArray samplesArr, jfloat speedFactor) {
    if (!samplesArr || speedFactor <= 0.05f) return env->NewFloatArray(0);
    jsize len = env->GetArrayLength(samplesArr);
    if (len <= 1) return samplesArr;
    int newLen = std::max(1, static_cast<int>(len / speedFactor));
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    std::vector<float> out(newLen);
    for (int i = 0; i < newLen; ++i) {
        double src = i * static_cast<double>(speedFactor);
        int i0 = std::min(static_cast<int>(src), len - 1);
        int i1 = std::min(i0 + 1, len - 1);
        double frac = src - i0;
        out[i] = static_cast<float>(samples[i0] * (1.0 - frac) + samples[i1] * frac);
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, JNI_ABORT);
    jfloatArray res = env->NewFloatArray(newLen);
    env->SetFloatArrayRegion(res, 0, newLen, out.data());
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_timeStretchWsola(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint sampleRate, jfloat tempoFactor) {
    if (!samplesArr || tempoFactor <= 0.1f) return env->NewFloatArray(0);
    jsize len = env->GetArrayLength(samplesArr);
    if (len < 1024) return samplesArr;

    int winLen = std::max(256, static_cast<int>(0.040f * sampleRate));
    int hopOut = winLen / 2;
    int hopIn = std::max(1, static_cast<int>(hopOut * tempoFactor));
    int newLen = std::max(1, static_cast<int>(len / tempoFactor));

    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);
    std::vector<float> win;
    buildWindow(winLen, WIN_HANN, win);
    std::vector<float> out(newLen, 0.0f);
    std::vector<float> norm(newLen, 0.0f);

    int inPos = 0;
    int outPos = 0;
    while (outPos < newLen && inPos < len) {
        for (int i = 0; i < winLen; ++i) {
            if (outPos + i < newLen && inPos + i < len) {
                out[outPos + i] += samples[inPos + i] * win[i];
                norm[outPos + i] += win[i];
            }
        }
        inPos += hopIn;
        outPos += hopOut;
    }

    for (int i = 0; i < newLen; ++i) {
        if (norm[i] > 1e-5f) out[i] /= norm[i];
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, JNI_ABORT);
    jfloatArray res = env->NewFloatArray(newLen);
    env->SetFloatArrayRegion(res, 0, newLen, out.data());
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_truncateSilence(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint sampleRate,
        jfloat thresholdDb, jfloat minSilenceSec, jfloat truncateToSec) {
    if (!samplesArr || sampleRate <= 0) return env->NewFloatArray(0);
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    float threshLin = dbToLinear(thresholdDb);
    int minSilSamples = std::max(1, static_cast<int>(minSilenceSec * sampleRate));
    int keepSamples = std::max(0, static_cast<int>(truncateToSec * sampleRate));

    std::vector<float> out;
    out.reserve(len);
    int silentCount = 0;

    for (int i = 0; i < len; ++i) {
        if (std::abs(samples[i]) < threshLin) {
            ++silentCount;
            if (silentCount <= minSilSamples || silentCount <= keepSamples) {
                out.push_back(samples[i]);
            }
        } else {
            silentCount = 0;
            out.push_back(samples[i]);
        }
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, JNI_ABORT);
    jfloatArray res = env->NewFloatArray(out.size());
    env->SetFloatArrayRegion(res, 0, out.size(), out.data());
    return res;
}

JNIEXPORT void JNICALL
Java_com_audacityandroid_dsp_NativeDsp_applyClickRemoval(
        JNIEnv* env, jobject, jfloatArray samplesArr, jfloat threshold, jint maxSpikeWidth) {
    if (!samplesArr) return;
    jsize len = env->GetArrayLength(samplesArr);
    if (len < 64) return;
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    int w = std::max(2, std::min(40, static_cast<int>(maxSpikeWidth)));
    float localAvg = 0.01f;
    for (int i = 1; i < len - w - 1; ++i) {
        localAvg = 0.995f * localAvg + 0.005f * std::abs(samples[i]);
        if (std::abs(samples[i]) > localAvg * threshold * 0.05f && std::abs(samples[i]) > 0.2f) {
            int end = std::min(static_cast<int>(len) - 1, i + w);
            float startV = samples[i - 1];
            float endV = samples[end];
            for (int k = i; k < end; ++k) {
                float t = static_cast<float>(k - i + 1) / static_cast<float>(end - i + 1);
                samples[k] = startV + (endV - startV) * t;
            }
            i = end;
        }
    }
    env->ReleaseFloatArrayElements(samplesArr, samples, 0);
}

JNIEXPORT jintArray JNICALL
Java_com_audacityandroid_dsp_NativeDsp_findClippingRegions(
        JNIEnv* env, jobject, jfloatArray samplesArr, jint startThreshold, jint stopThreshold) {
    if (!samplesArr) return env->NewIntArray(0);
    jsize len = env->GetArrayLength(samplesArr);
    jfloat* samples = env->GetFloatArrayElements(samplesArr, nullptr);

    std::vector<jint> regions;
    int runStart = -1;
    int clipCount = 0;
    int nonClipCount = 0;

    for (int i = 0; i < len; ++i) {
        if (std::abs(samples[i]) >= 0.999f) {
            if (runStart < 0) runStart = i;
            ++clipCount;
            nonClipCount = 0;
        } else if (runStart >= 0) {
            ++nonClipCount;
            if (nonClipCount >= stopThreshold) {
                if (clipCount >= startThreshold) {
                    regions.push_back(runStart);
                    regions.push_back(i - nonClipCount);
                }
                runStart = -1;
                clipCount = 0;
                nonClipCount = 0;
            }
        }
    }
    if (runStart >= 0 && clipCount >= startThreshold) {
        regions.push_back(runStart);
        regions.push_back(len - 1);
    }

    env->ReleaseFloatArrayElements(samplesArr, samples, JNI_ABORT);
    jintArray res = env->NewIntArray(regions.size());
    env->SetIntArrayRegion(res, 0, regions.size(), regions.data());
    return res;
}

}  // extern "C"
