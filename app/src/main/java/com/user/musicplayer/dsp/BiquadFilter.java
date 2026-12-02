package com.user.musicplayer.dsp;

/**
 * Filtro Biquadrático (Biquad IIR) de segunda ordem.
 * <p>
 * Implementa a equação de diferença direta transposta (Direct Form II Transposed):
 * <pre>
 *   y[n] = b0*x[n] + b1*x[n-1] + b2*x[n-2] - a1*y[n-1] - a2*y[n-2]
 * </pre>
 * com coeficientes normalizados (a0 = 1.0).
 * <p>
 * Suporta configuração direta de coeficientes e presets de filtros comuns:
 * Peak/Bell, Low Shelf, High Shelf, High Pass, Low Pass, Notch e All-Pass,
 * baseados no Audio EQ Cookbook de Robert Bristow-Johnson.
 * <p>
 * Todos os cálculos internos usam precisão dupla ({@code double}) para gerar
 * coeficientes {@code float} estáveis, minimizando erro de arredondamento.
 */
public class BiquadFilter {

    private float b0, b1, b2;
    private float a1, a2;

    private float x1, x2;
    private float y1, y2;

    public BiquadFilter() {
        reset();
    }

    public void reset() {
        b0 = 1f; b1 = 0f; b2 = 0f;
        a1 = 0f; a2 = 0f;
        resetState();
    }

    public void resetState() {
        x1 = 0f; x2 = 0f;
        y1 = 0f; y2 = 0f;
    }

    /**
     * Define coeficientes brutos (já normalizados por a0).
     * Valida NaN/Inf e reinicia o estado para evitar estalos.
     */
    public void setCoefficients(float b0, float b1, float b2, float a1, float a2) {
        if (Float.isNaN(b0) || Float.isNaN(b1) || Float.isNaN(b2) ||
            Float.isNaN(a1) || Float.isNaN(a2) ||
            Float.isInfinite(b0) || Float.isInfinite(b1) || Float.isInfinite(b2) ||
            Float.isInfinite(a1) || Float.isInfinite(a2)) {
            reset();
            return;
        }

        this.b0 = b0;
        this.b1 = b1;
        this.b2 = b2;
        this.a1 = a1;
        this.a2 = a2;

        resetState();
    }

    /**
     * Processa uma única amostra mono.
     */
    public float processSample(float input) {
        float output = b0 * input + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;

        x2 = x1;
        x1 = input;
        y2 = y1;
        y1 = output;

        return output;
    }

    /**
     * Processa um bloco mono.
     */
    public void processBlock(float[] inputs, float[] outputs, int length) {
        if (inputs == null || outputs == null || length <= 0 ||
            inputs.length < length || outputs.length < length) return;

        for (int i = 0; i < length; i++) {
            outputs[i] = processSample(inputs[i]);
        }
    }

    /**
     * Processa um bloco estéreo (canais independentes com os mesmos coeficientes).
     */
    public void processStereoBlock(float[] leftInputs, float[] rightInputs,
                                   float[] leftOutputs, float[] rightOutputs, int length) {
        if (leftInputs == null || rightInputs == null || leftOutputs == null || rightOutputs == null ||
            length <= 0 || leftInputs.length < length || rightInputs.length < length ||
            leftOutputs.length < length || rightOutputs.length < length) return;

        for (int i = 0; i < length; i++) {
            leftOutputs[i] = processSample(leftInputs[i]);
            rightOutputs[i] = processSample(rightInputs[i]);
        }
    }

    /* ==================== Presets de filtros (RBJ Cookbook) ==================== */

    /**
     * Filtro Peak / Bell.
     * @param centerFreq Frequência central em Hz.
     * @param q Fator Q (largura de banda).
     * @param gainDb Ganho em dB (positivo = realce, negativo = corte).
     * @param sampleRate Taxa de amostragem em Hz.
     */
    public void setPeakFilter(float centerFreq, float q, float gainDb, float sampleRate) {
        if (sampleRate <= 0f) return;
        double fs = sampleRate;
        double fc = clampD(centerFreq, 1.0, fs / 2.0 - 1.0);
        double qVal = clampD(q, 0.1, 24.0);
        double gain = clampD(gainDb, -24.0, 18.0);

        double w0 = 2.0 * Math.PI * fc / fs;
        double sinW0 = Math.sin(w0);
        double cosW0 = Math.cos(w0);
        double alpha = sinW0 / (2.0 * qVal);

        double A = Math.pow(10.0, gain / 40.0);

        double b0 = 1.0 + alpha * A;
        double b1 = -2.0 * cosW0;
        double b2 = 1.0 - alpha * A;
        double a0 = 1.0 + alpha / A;
        double a1 = -2.0 * cosW0;
        double a2 = 1.0 - alpha / A;

        setCoefficients(
            (float) (b0 / a0), (float) (b1 / a0), (float) (b2 / a0),
            (float) (a1 / a0), (float) (a2 / a0)
        );
    }

    /**
     * Filtro Low Shelf.
     * @param shelfFreq Frequência de prateleira em Hz.
     * @param q Fator Q / inclinação.
     * @param gainDb Ganho em dB.
     * @param sampleRate Taxa de amostragem em Hz.
     */
    public void setLowShelfFilter(float shelfFreq, float q, float gainDb, float sampleRate) {
        if (sampleRate <= 0f) return;
        double fs = sampleRate;
        double fc = clampD(shelfFreq, 1.0, fs / 2.0 - 1.0);
        double qVal = clampD(q, 0.1, 24.0);
        double gain = clampD(gainDb, -24.0, 18.0);

        double w0 = 2.0 * Math.PI * fc / fs;
        double sinW0 = Math.sin(w0);
        double cosW0 = Math.cos(w0);
        double alpha = sinW0 / (2.0 * qVal);

        double A = Math.pow(10.0, gain / 40.0);
        double sqrtA = Math.sqrt(A);

        double b0 = A * ((A + 1.0) - (A - 1.0) * cosW0 + 2.0 * sqrtA * alpha);
        double b1 = 2.0 * A * ((A - 1.0) - (A + 1.0) * cosW0);
        double b2 = A * ((A + 1.0) - (A - 1.0) * cosW0 - 2.0 * sqrtA * alpha);
        double a0 = (A + 1.0) + (A - 1.0) * cosW0 + 2.0 * sqrtA * alpha;
        double a1 = -2.0 * ((A - 1.0) + (A + 1.0) * cosW0);
        double a2 = (A + 1.0) + (A - 1.0) * cosW0 - 2.0 * sqrtA * alpha;

        setCoefficients(
            (float) (b0 / a0), (float) (b1 / a0), (float) (b2 / a0),
            (float) (a1 / a0), (float) (a2 / a0)
        );
    }

    /**
     * Filtro High Shelf.
     */
    public void setHighShelfFilter(float shelfFreq, float q, float gainDb, float sampleRate) {
        if (sampleRate <= 0f) return;
        double fs = sampleRate;
        double fc = clampD(shelfFreq, 1.0, fs / 2.0 - 1.0);
        double qVal = clampD(q, 0.1, 24.0);
        double gain = clampD(gainDb, -24.0, 18.0);

        double w0 = 2.0 * Math.PI * fc / fs;
        double sinW0 = Math.sin(w0);
        double cosW0 = Math.cos(w0);
        double alpha = sinW0 / (2.0 * qVal);

        double A = Math.pow(10.0, gain / 40.0);
        double sqrtA = Math.sqrt(A);

        double b0 = A * ((A + 1.0) + (A - 1.0) * cosW0 + 2.0 * sqrtA * alpha);
        double b1 = -2.0 * A * ((A - 1.0) + (A + 1.0) * cosW0);
        double b2 = A * ((A + 1.0) + (A - 1.0) * cosW0 - 2.0 * sqrtA * alpha);
        double a0 = (A + 1.0) - (A - 1.0) * cosW0 + 2.0 * sqrtA * alpha;
        double a1 = 2.0 * ((A - 1.0) - (A + 1.0) * cosW0);
        double a2 = (A + 1.0) - (A - 1.0) * cosW0 - 2.0 * sqrtA * alpha;

        setCoefficients(
            (float) (b0 / a0), (float) (b1 / a0), (float) (b2 / a0),
            (float) (a1 / a0), (float) (a2 / a0)
        );
    }

    /**
     * Filtro High Pass (2ª ordem, Butterworth por padrão com Q=0.707).
     */
    public void setHighPassFilter(float cutoffFreq, float q, float sampleRate) {
        if (sampleRate <= 0f) return;
        double fs = sampleRate;
        double fc = clampD(cutoffFreq, 1.0, fs / 2.0 - 1.0);
        double qVal = clampD(q, 0.1, 24.0);

        double w0 = 2.0 * Math.PI * fc / fs;
        double sinW0 = Math.sin(w0);
        double cosW0 = Math.cos(w0);
        double alpha = sinW0 / (2.0 * qVal);

        double b0 = (1.0 + cosW0) / 2.0;
        double b1 = -(1.0 + cosW0);
        double b2 = (1.0 + cosW0) / 2.0;
        double a0 = 1.0 + alpha;
        double a1 = -2.0 * cosW0;
        double a2 = 1.0 - alpha;

        setCoefficients(
            (float) (b0 / a0), (float) (b1 / a0), (float) (b2 / a0),
            (float) (a1 / a0), (float) (a2 / a0)
        );
    }

    /**
     * Filtro Low Pass (2ª ordem, Butterworth por padrão com Q=0.707).
     */
    public void setLowPassFilter(float cutoffFreq, float q, float sampleRate) {
        if (sampleRate <= 0f) return;
        double fs = sampleRate;
        double fc = clampD(cutoffFreq, 1.0, fs / 2.0 - 1.0);
        double qVal = clampD(q, 0.1, 24.0);

        double w0 = 2.0 * Math.PI * fc / fs;
        double sinW0 = Math.sin(w0);
        double cosW0 = Math.cos(w0);
        double alpha = sinW0 / (2.0 * qVal);

        double b0 = (1.0 - cosW0) / 2.0;
        double b1 = 1.0 - cosW0;
        double b2 = (1.0 - cosW0) / 2.0;
        double a0 = 1.0 + alpha;
        double a1 = -2.0 * cosW0;
        double a2 = 1.0 - alpha;

        setCoefficients(
            (float) (b0 / a0), (float) (b1 / a0), (float) (b2 / a0),
            (float) (a1 / a0), (float) (a2 / a0)
        );
    }

    /**
     * Filtro Notch (banda-rejeição ultra-estreita).
     */
    public void setNotchFilter(float centerFreq, float q, float sampleRate) {
        if (sampleRate <= 0f) return;
        double fs = sampleRate;
        double fc = clampD(centerFreq, 1.0, fs / 2.0 - 1.0);
        double qVal = clampD(q, 0.1, 24.0);

        double w0 = 2.0 * Math.PI * fc / fs;
        double sinW0 = Math.sin(w0);
        double cosW0 = Math.cos(w0);
        double alpha = sinW0 / (2.0 * qVal);

        double b0 = 1.0;
        double b1 = -2.0 * cosW0;
        double b2 = 1.0;
        double a0 = 1.0 + alpha;
        double a1 = -2.0 * cosW0;
        double a2 = 1.0 - alpha;

        setCoefficients(
            (float) (b0 / a0), (float) (b1 / a0), (float) (b2 / a0),
            (float) (a1 / a0), (float) (a2 / a0)
        );
    }

    /**
     * Filtro All-Pass (altera apenas a fase, mantém magnitude inalterada).
     */
    public void setAllPassFilter(float centerFreq, float q, float sampleRate) {
        if (sampleRate <= 0f) return;
        double fs = sampleRate;
        double fc = clampD(centerFreq, 1.0, fs / 2.0 - 1.0);
        double qVal = clampD(q, 0.1, 24.0);

        double w0 = 2.0 * Math.PI * fc / fs;
        double sinW0 = Math.sin(w0);
        double cosW0 = Math.cos(w0);
        double alpha = sinW0 / (2.0 * qVal);

        double b0 = 1.0 - alpha;
        double b1 = -2.0 * cosW0;
        double b2 = 1.0 + alpha;
        double a0 = 1.0 + alpha;
        double a1 = -2.0 * cosW0;
        double a2 = 1.0 - alpha;

        setCoefficients(
            (float) (b0 / a0), (float) (b1 / a0), (float) (b2 / a0),
            (float) (a1 / a0), (float) (a2 / a0)
        );
    }

    /* ==================== Utilitários ==================== */

    private static double clampD(double v, double min, double max) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return min;
        return Math.max(min, Math.min(max, v));
    }

    public float getB0() { return b0; }
    public float getB1() { return b1; }
    public float getB2() { return b2; }
    public float getA1() { return a1; }
    public float getA2() { return a2; }
}
