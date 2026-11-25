package com.audacityandroid.dsp

object NativeDsp {
    init {
        System.loadLibrary("audacity_dsp")
    }

    external fun computePeaks(
        samples: FloatArray,
        startIdx: Int,
        endIdx: Int,
        numBuckets: Int
    ): FloatArray

    external fun computeSpectrogram(
        samples: FloatArray,
        startIdx: Int,
        endIdx: Int,
        cols: Int,
        fftSize: Int,
        windowType: Int
    ): FloatArray

    external fun plotSpectrum(
        samples: FloatArray,
        fftSize: Int,
        windowType: Int
    ): FloatArray

    external fun extractNoiseProfile(
        samples: FloatArray,
        fftSize: Int
    ): FloatArray

    external fun applyNoiseReduction(
        samples: FloatArray,
        profile: FloatArray,
        reductionDb: Float,
        sensitivity: Float,
        smoothingBands: Int
    )

    external fun generateToneOrChirp(
        numSamples: Int,
        sampleRate: Int,
        waveform: Int,
        startFreq: Double,
        endFreq: Double,
        startAmp: Float,
        endAmp: Float,
        logInterp: Boolean
    ): FloatArray

    external fun generateNoise(
        numSamples: Int,
        noiseType: Int,
        amplitude: Float
    ): FloatArray

    external fun generateRhythmTrack(
        sampleRate: Int,
        bpm: Double,
        beatsPerBar: Int,
        numBars: Int,
        accentMidi: Int,
        regularMidi: Int
    ): FloatArray

    external fun generatePluck(
        numSamples: Int,
        sampleRate: Int,
        freqHz: Double
    ): FloatArray

    external fun findPeakDb(samples: FloatArray): Float

    external fun applyAmplify(samples: FloatArray, gainDb: Float, allowClipping: Boolean)
    external fun applyNormalize(samples: FloatArray, targetPeakDb: Float, removeDc: Boolean)
    external fun applyCompressor(
        samples: FloatArray,
        sampleRate: Int,
        thresholdDb: Float,
        noiseFloorDb: Float,
        ratio: Float,
        attackSec: Float,
        releaseSec: Float,
        makeupGain: Boolean
    )

    external fun applyLimiter(samples: FloatArray, mode: Int, thresholdDb: Float, makeupDb: Float)
    external fun applyBassTreble(
        samples: FloatArray,
        sampleRate: Int,
        bassDb: Float,
        trebleDb: Float,
        levelDb: Float
    )

    external fun applyGraphicEq(samples: FloatArray, sampleRate: Int, bandGainsDb: FloatArray)
    external fun applyEcho(samples: FloatArray, sampleRate: Int, delaySec: Float, decay: Float)
    external fun applyReverb(
        samples: FloatArray,
        sampleRate: Int,
        roomSizePct: Float,
        preDelayMs: Float,
        dampingPct: Float,
        wetDb: Float,
        dryDb: Float
    )

    external fun applyPhaser(
        samples: FloatArray,
        sampleRate: Int,
        stages: Int,
        dryWet: Float,
        lfoFreq: Float,
        depth: Float,
        feedbackPct: Float
    )

    external fun applyWahwah(
        samples: FloatArray,
        sampleRate: Int,
        lfoFreq: Float,
        depthPct: Float,
        resonance: Float,
        freqOffsetPct: Float
    )

    external fun applyDistortion(samples: FloatArray, type: Int, drive: Float, makeupDb: Float)
    external fun applyFade(samples: FloatArray, fadeIn: Boolean)
    external fun applyInvert(samples: FloatArray)
    external fun applyReverse(samples: FloatArray)
    external fun resampleLinear(samples: FloatArray, speedFactor: Float): FloatArray
    external fun timeStretchWsola(samples: FloatArray, sampleRate: Int, tempoFactor: Float): FloatArray
    external fun truncateSilence(
        samples: FloatArray,
        sampleRate: Int,
        thresholdDb: Float,
        minSilenceSec: Float,
        truncateToSec: Float
    ): FloatArray

    external fun applyClickRemoval(samples: FloatArray, threshold: Float, maxSpikeWidth: Int)
    external fun findClippingRegions(samples: FloatArray, startThreshold: Int, stopThreshold: Int): IntArray
}
