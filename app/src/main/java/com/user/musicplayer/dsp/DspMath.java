package com.user.musicplayer.dsp;

/**
 * Utilitários matemáticos DSP em precisão dupla (64-bit float / double).
 * Garante segurança numérica absoluta contra NaN, Inf, divisão por zero e instabilidade próxima a DC/Nyquist.
 */
public final class DspMath {

    public static final double MIN_SAMPLE_RATE = 8000.0;
    public static final double MAX_SAMPLE_RATE = 384000.0;
    public static final double MIN_FREQ_HZ = 15.0;
    public static final double MAX_FREQ_HZ = 22000.0;
    public static final double MIN_Q = 0.1;
    public static final double MAX_Q = 24.0;
    public static final double MIN_GAIN_DB = -24.0;
    public static final double MAX_GAIN_DB = 18.0;
    public static final double DENORMAL_OFFSET = 1e-24;
    public static final double EPSILON = 1e-12;

    private DspMath() {}

    public static double clamp(double value, double min, double max) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    public static double sanitizeSampleRate(double sampleRate) {
        if (Double.isNaN(sampleRate) || Double.isInfinite(sampleRate) || sampleRate < MIN_SAMPLE_RATE) {
            return 48000.0;
        }
        return Math.min(sampleRate, MAX_SAMPLE_RATE);
    }

    /**
     * Limita a frequência de corte com margem de segurança abaixo de Nyquist (0.495 * fs)
     * para evitar colapso de tangente/seno em filtros IIR biquad.
     */
    public static double sanitizeFrequency(double freqHz, double sampleRate) {
        double fs = sanitizeSampleRate(sampleRate);
        double nyquistSafe = fs * 0.495;
        double upper = Math.min(MAX_FREQ_HZ, nyquistSafe);
        double lower = Math.min(MIN_FREQ_HZ, upper * 0.5);
        return clamp(freqHz, lower, upper);
    }

    public static double sanitizeQ(double q) {
        return clamp(q, MIN_Q, MAX_Q);
    }

    /**
     * Arredonda e limita o ganho em passos de 0.1 dB dentro de [-24.0, +18.0] dB.
     */
    public static double sanitizeGainDb(double gainDb) {
        double clamped = clamp(gainDb, MIN_GAIN_DB, MAX_GAIN_DB);
        return Math.round(clamped * 10.0) / 10.0;
    }

    public static double sanitizeSample(double x) {
        if (Double.isNaN(x) || Double.isInfinite(x)) {
            return 0.0;
        }
        // Previne denormais em CPUs ARM/x86
        if (Math.abs(x) < DENORMAL_OFFSET) {
            return 0.0;
        }
        return x;
    }

    public static double dbToLinear(double db) {
        if (Double.isNaN(db) || Double.isInfinite(db)) {
            return 1.0;
        }
        if (db <= -120.0) {
            return 0.0;
        }
        return Math.pow(10.0, db / 20.0);
    }

    public static double linearToDb(double linear) {
        double abs = Math.abs(linear);
        if (Double.isNaN(abs) || abs < 1e-12) {
            return -120.0;
        }
        return 20.0 * Math.log10(abs);
    }

    /**
     * Converte distância acústica em centímetros para atraso em milissegundos (velocidade do som ~343.2 m/s a 20°C).
     */
    public static double cmToMs(double cm) {
        return clamp(cm, 0.0, 1029.6) / 34.32;
    }

    public static double msToCm(double ms) {
        return clamp(ms, 0.0, 30.0) * 34.32;
    }

    /**
     * Interpolação cúbica de Hermite (4 pontos) usada para detecção de True Peak (4x oversampling)
     * e leitura fracionária de linha de atraso (Time Alignment).
     */
    public static double cubicHermite(double y0, double y1, double y2, double y3, double t) {
        double c0 = y1;
        double c1 = 0.5 * (y2 - y0);
        double c2 = y0 - 2.5 * y1 + 2.0 * y2 - 0.5 * y3;
        double c3 = 0.5 * (y3 - y0) + 1.5 * (y1 - y2);
        return ((c3 * t + c2) * t + c1) * t + c0;
    }

    /**
     * Suavizador exponencial de parâmetros em tempo real (Zero Zipper Noise).
     */
    public static final class SmoothedValue {
        private double current;
        private double target;
        private double coeff;

        public SmoothedValue(double initialValue, double sampleRate, double timeMs) {
            this.current = initialValue;
            this.target = initialValue;
            setTimeConstant(sampleRate, timeMs);
        }

        public void setTimeConstant(double sampleRate, double timeMs) {
            double fs = sanitizeSampleRate(sampleRate);
            double tSec = Math.max(0.0005, timeMs * 0.001);
            this.coeff = Math.exp(-1.0 / (fs * tSec));
        }

        public void setTarget(double target) {
            if (!Double.isNaN(target) && !Double.isInfinite(target)) {
                this.target = target;
            }
        }

        public void snapTo(double value) {
            if (!Double.isNaN(value) && !Double.isInfinite(value)) {
                this.current = value;
                this.target = value;
            }
        }

        public double next() {
            current = target + coeff * (current - target);
            if (Math.abs(current - target) < 1e-11) {
                current = target;
            }
            return current;
        }

        public double getCurrent() {
            return current;
        }

        public double getTarget() {
            return target;
        }

        public boolean isSettled() {
            return current == target;
        }
    }
}
