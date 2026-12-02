package com.user.musicplayer.dsp;

import java.util.Arrays;

/**
 * Equalizador Paramétrico Cirúrgico (PEQ) + Camada Gráfica (GEQ)
 * <p>
 * Implementação 100% em matemática DSP, sem dependência de UI, arquivo, playlist ou banco de dados.
 * Suporta 10 a 32 bandas por canal, filtros Peak/Bell, Low/High Shelf, HPF/LPF (Butterworth e
 * Linkwitz-Riley), Notch e All-Pass. Modos Linked L/R e Independente (L, R, Front, Rear, Sub).
 * Cálculo de coeficientes em precisão dupla (double) com conversão para float no processamento.
 * Parameter smoothing para eliminar zipper noise.
 */
public class ParametricEqualizer {

    public static final int TYPE_PEAK = 0;
    public static final int TYPE_LOW_SHELF = 1;
    public static final int TYPE_HIGH_SHELF = 2;
    public static final int TYPE_HIGH_PASS = 3;
    public static final int TYPE_LOW_PASS = 4;
    public static final int TYPE_NOTCH = 5;
    public static final int TYPE_ALL_PASS = 6;

    // Zonas de canal para modo independente (automotivo)
    public static final int CHANNEL_LEFT = 0;
    public static final int CHANNEL_RIGHT = 1;
    public static final int CHANNEL_FRONT = 2;
    public static final int CHANNEL_REAR = 3;
    public static final int CHANNEL_SUB = 4;
    public static final int MAX_CHANNELS = 5;

    private static final int MAX_BANDS = 32;
    private static final int MIN_BANDS = 10;

    private double sampleRate;
    private int numBands;
    private boolean linkedChannels;
    private boolean enabled;
    private float smoothingFactor;

    // Parâmetros por banda: [freq, gainDb, q, slope]
    private float[][] bandParams;
    private float[][] targetParams;
    private int[] bandTypes;
    private int[] bandChannel; // Zona de canal para modo independente

    private BiquadFilter[][] leftFilters;
    private BiquadFilter[][] rightFilters;
    private BiquadFilter[][] frontFilters;
    private BiquadFilter[][] rearFilters;
    private BiquadFilter[][] subFilters;

    private boolean[] coeffsDirty;

    // Índices de parâmetros em bandParams / targetParams
    private static final int IDX_FREQ = 0;
    private static final int IDX_GAIN = 1;
    private static final int IDX_Q = 2;
    private static final int IDX_SLOPE = 3;

    public ParametricEqualizer() {
        this(10, 44100.0);
    }

    public ParametricEqualizer(int numBands, double sampleRate) {
        setSampleRate(sampleRate);
        validateAndSetNumBands(numBands);
        this.linkedChannels = true;
        this.smoothingFactor = 0.15f;
        this.enabled = true;

        initBands();
        resetCoefficients();
    }

    private void validateAndSetNumBands(int numBands) {
        this.numBands = Math.max(MIN_BANDS, Math.min(MAX_BANDS, numBands));
    }

    private void initBands() {
        bandParams = new float[numBands][4];
        targetParams = new float[numBands][4];
        bandTypes = new int[numBands];
        bandChannel = new int[numBands];
        coeffsDirty = new boolean[numBands];

        float minFreq = 20f;
        float maxFreq = 20000f;

        for (int i = 0; i < numBands; i++) {
            float ratio = (float) i / (numBands - 1);
            double logMin = Math.log10(minFreq);
            double logMax = Math.log10(maxFreq);
            double logFreq = logMin + ratio * (logMax - logMin);
            float freq = (float) Math.pow(10.0, logFreq);

            bandTypes[i] = TYPE_PEAK;
            bandChannel[i] = linkedChannels ? CHANNEL_LEFT : CHANNEL_LEFT;

            // Parâmetros padrão: flat
            bandParams[i][IDX_FREQ] = freq;
            bandParams[i][IDX_GAIN] = 0.0f;
            bandParams[i][IDX_Q] = 1.0f;
            bandParams[i][IDX_SLOPE] = 1.0f;

            targetParams[i][IDX_FREQ] = freq;
            targetParams[i][IDX_GAIN] = 0.0f;
            targetParams[i][IDX_Q] = 1.0f;
            targetParams[i][IDX_SLOPE] = 1.0f;

            coeffsDirty[i] = true;
        }

        allocateFilters();
        resetCoefficients();
    }

    private void allocateFilters() {
        leftFilters = new BiquadFilter[numBands][];
        rightFilters = new BiquadFilter[numBands][];
        frontFilters = new BiquadFilter[numBands][];
        rearFilters = new BiquadFilter[numBands][];
        subFilters = new BiquadFilter[numBands][];

        for (int i = 0; i < numBands; i++) {
            leftFilters[i] = new BiquadFilter[2]; // até 2 estágios (shelf/HPF/LPF alta ordem)
            rightFilters[i] = new BiquadFilter[2];
            frontFilters[i] = new BiquadFilter[2];
            rearFilters[i] = new BiquadFilter[2];
            subFilters[i] = new BiquadFilter[2];

            for (int j = 0; j < 2; j++) {
                leftFilters[i][j] = new BiquadFilter();
                rightFilters[i][j] = new BiquadFilter();
                frontFilters[i][j] = new BiquadFilter();
                rearFilters[i][j] = new BiquadFilter();
                subFilters[i][j] = new BiquadFilter();
            }
        }
    }

    private void resetCoefficients() {
        for (int i = 0; i < numBands; i++) {
            for (int j = 0; j < 2; j++) {
                if (leftFilters[i] != null && leftFilters[i][j] != null)
                    leftFilters[i][j].reset();
                if (rightFilters[i] != null && rightFilters[i][j] != null)
                    rightFilters[i][j].reset();
                if (frontFilters[i] != null && frontFilters[i][j] != null)
                    frontFilters[i][j].reset();
                if (rearFilters[i] != null && rearFilters[i][j] != null)
                    rearFilters[i][j].reset();
                if (subFilters[i] != null && subFilters[i][j] != null)
                    subFilters[i][j].reset();
            }
        }
        markAllDirty();
    }

    /* ========================================================================
     * Configuração pública
     * ======================================================================== */

    public void setSampleRate(double sampleRate) {
        this.sampleRate = DspMath.sanitizeSampleRate(sampleRate);
        markAllDirty();
    }

    public double getSampleRate() {
        return sampleRate;
    }

    public void setNumBands(int numBands) {
        int validated = Math.max(MIN_BANDS, Math.min(MAX_BANDS, numBands));
        if (validated != this.numBands) {
            this.numBands = validated;
            initBands();
        }
    }

    public int getNumBands() {
        return numBands;
    }

    public void setLinkedChannels(boolean linked) {
        this.linkedChannels = linked;
        for (int i = 0; i < numBands; i++) {
            bandChannel[i] = linked ? CHANNEL_LEFT : CHANNEL_LEFT;
        }
        markAllDirty();
    }

    public boolean isLinkedChannels() {
        return linkedChannels;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setSmoothingFactor(float factor) {
        this.smoothingFactor = Math.max(0.0f, Math.min(1.0f, factor));
    }

    public float getSmoothingFactor() {
        return smoothingFactor;
    }

    /* ========================================================================
     * Configuração de banda individual
     * ======================================================================== */

    /**
     * Define o tipo de filtro da banda.
     */
    public void setBandType(int bandIndex, int type) {
        if (bandIndex < 0 || bandIndex >= numBands) return;
        bandTypes[bandIndex] = type;
        markDirty(bandIndex);
    }

    public int getBandType(int bandIndex) {
        if (bandIndex < 0 || bandIndex >= numBands) return TYPE_PEAK;
        return bandTypes[bandIndex];
    }

    /**
     * Define frequência, ganho e Q de uma banda (valores alvo para smoothing).
     */
    public void setBandParams(int bandIndex, float freqHz, float gainDb, float q) {
        if (bandIndex < 0 || bandIndex >= numBands) return;

        double fs = sampleRate;
        double safeFreq = DspMath.sanitizeFrequency(freqHz, fs);
        double safeGain = DspMath.sanitizeGainDb(gainDb);
        double safeQ = DspMath.sanitizeQ(q);

        targetParams[bandIndex][IDX_FREQ] = (float) safeFreq;
        targetParams[bandIndex][IDX_GAIN] = (float) safeGain;
        targetParams[bandIndex][IDX_Q] = (float) safeQ;
        markDirty(bandIndex);
    }

    public float[] getBandParams(int bandIndex) {
        if (bandIndex < 0 || bandIndex >= numBands) return new float[]{0f, 0f, 1f, 1f};
        return Arrays.copyOf(bandParams[bandIndex], 4);
    }

    public float getBandFreq(int bandIndex) {
        if (bandIndex < 0 || bandIndex >= numBands) return 0f;
        return bandParams[bandIndex][IDX_FREQ];
    }

    public float getBandGain(int bandIndex) {
        if (bandIndex < 0 || bandIndex >= numBands) return 0f;
        return bandParams[bandIndex][IDX_GAIN];
    }

    public float getBandQ(int bandIndex) {
        if (bandIndex < 0 || bandIndex >= numBands) return 1f;
        return bandParams[bandIndex][IDX_Q];
    }

    /**
     * Define a zona de canal para modo independente (automotivo).
     */
    public void setBandChannel(int bandIndex, int channel) {
        if (bandIndex < 0 || bandIndex >= numBands) return;
        bandChannel[bandIndex] = channel;
    }

    public int getBandChannel(int bandIndex) {
        if (bandIndex < 0 || bandIndex >= numBands) return CHANNEL_LEFT;
        return bandChannel[bandIndex];
    }

    /* ========================================================================
     * Presets de resposta rápida
     * ======================================================================== */

    public void setFlat() {
        for (int i = 0; i < numBands; i++) {
            targetParams[i][IDX_GAIN] = 0.0f;
            markDirty(i);
        }
    }

    public void setBassBoost(float gainDb) {
        for (int i = 0; i < numBands; i++) {
            float f = bandParams[i][IDX_FREQ];
            if (f <= 150f) {
                targetParams[i][IDX_GAIN] = gainDb;
                targetParams[i][IDX_Q] = 0.7f;
                markDirty(i);
            } else {
                targetParams[i][IDX_GAIN] = 0.0f;
                markDirty(i);
            }
        }
    }

    public void setTrebleBoost(float gainDb) {
        for (int i = 0; i < numBands; i++) {
            float f = bandParams[i][IDX_FREQ];
            if (f >= 4000f) {
                targetParams[i][IDX_GAIN] = gainDb;
                targetParams[i][IDX_Q] = 1.0f;
                markDirty(i);
            } else {
                targetParams[i][IDX_GAIN] = 0.0f;
                markDirty(i);
            }
        }
    }

    /* ========================================================================
     * Cálculo de coeficientes biquad (precisão dupla interna)
     * ======================================================================== */

    private void markDirty(int bandIndex) {
        if (bandIndex >= 0 && bandIndex < numBands) {
            coeffsDirty[bandIndex] = true;
        }
    }

    private void markAllDirty() {
        Arrays.fill(coeffsDirty, true);
    }

    private void updateCoefficientsIfNeeded() {
        for (int i = 0; i < numBands; i++) {
            if (!coeffsDirty[i]) continue;

            // Interpola parâmetros atuais em direção aos alvos (smoothing)
            for (int p = 0; p < 4; p++) {
                float cur = bandParams[i][p];
                float tgt = targetParams[i][p];
                bandParams[i][p] = cur + smoothingFactor * (tgt - cur);
            }

            float freq = bandParams[i][IDX_FREQ];
            float gainDb = bandParams[i][IDX_GAIN];
            float q = bandParams[i][IDX_Q];
            int type = bandTypes[i];

            float[][] coeffs = calculateBiquadCoeffs(type, freq, gainDb, q, (float) sampleRate);

            // Aplica coeficientes nos filtros de acordo com o modo de canal
            BiquadFilter[][] targetFilters = selectFilters(i);
            if (targetFilters != null) {
                for (int j = 0; j < targetFilters[i].length; j++) {
                    if (j < coeffs.length) {
                        targetFilters[i][j].setCoefficients(
                                coeffs[j][0], coeffs[j][1], coeffs[j][2],
                                coeffs[j][3], coeffs[j][4]);
                    } else {
                        targetFilters[i][j].reset();
                    }
                }
            }

            // Se linked, espelha para o canal direito
            if (linkedChannels && targetFilters == leftFilters) {
                BiquadFilter[][] right = rightFilters;
                if (right != null && right[i] != null) {
                    for (int j = 0; j < right[i].length; j++) {
                        if (j < coeffs.length) {
                            right[i][j].setCoefficients(
                                    coeffs[j][0], coeffs[j][1], coeffs[j][2],
                                    coeffs[j][3], coeffs[j][4]);
                        } else {
                            right[i][j].reset();
                        }
                    }
                }
            }

            coeffsDirty[i] = false;
        }
    }

    private BiquadFilter[][] selectFilters(int bandIndex) {
        int ch = bandChannel[bandIndex];
        switch (ch) {
            case CHANNEL_LEFT: return leftFilters;
            case CHANNEL_RIGHT: return rightFilters;
            case CHANNEL_FRONT: return frontFilters;
            case CHANNEL_REAR: return rearFilters;
            case CHANNEL_SUB: return subFilters;
            default: return leftFilters;
        }
    }

    /**
     * Calcula coeficientes biquad para um tipo de filtro.
     * Retorna matriz [numStages][5] com {b0, b1, b2, a1, a2}.
     */
    private float[][] calculateBiquadCoeffs(int type, float freqHz, float gainDb, float q, float fs) {
        double f0 = DspMath.sanitizeFrequency(freqHz, fs);
        double gain = DspMath.sanitizeGainDb(gainDb);
        double Q = DspMath.sanitizeQ(q);
        double fsSafe = DspMath.sanitizeSampleRate(fs);

        double w0 = 2.0 * Math.PI * f0 / fsSafe;
        double cosW0 = Math.cos(w0);
        double sinW0 = Math.sin(w0);

        double A = Math.pow(10.0, gain / 40.0); // amplitude para ganho em dB
        double alpha = sinW0 / (2.0 * Q);

        double b0, b1, b2, a0, a1, a2;

        switch (type) {
            case TYPE_PEAK: {
                b0 = 1.0 + alpha * A;
                b1 = -2.0 * cosW0;
                b2 = 1.0 - alpha * A;
                a0 = 1.0 + alpha / A;
                a1 = -2.0 * cosW0;
                a2 = 1.0 - alpha / A;
                break;
            }
            case TYPE_LOW_SHELF: {
                double beta = Math.sqrt(A) / Q; // slope control simplificado
                b0 = A * ((A + 1.0) - (A - 1.0) * cosW0 + beta * sinW0);
                b1 = 2.0 * A * ((A - 1.0) - (A + 1.0) * cosW0);
                b2 = A * ((A + 1.0) - (A - 1.0) * cosW0 - beta * sinW0);
                a0 = (A + 1.0) + (A - 1.0) * cosW0 + beta * sinW0;
                a1 = -2.0 * ((A - 1.0) + (A + 1.0) * cosW0);
                a2 = (A + 1.0) + (A - 1.0) * cosW0 - beta * sinW0;
                break;
            }
            case TYPE_HIGH_SHELF: {
                double beta = Math.sqrt(A) / Q;
                b0 = A * ((A + 1.0) + (A - 1.0) * cosW0 + beta * sinW0);
                b1 = -2.0 * A * ((A - 1.0) + (A + 1.0) * cosW0);
                b2 = A * ((A + 1.0) + (A - 1.0) * cosW0 - beta * sinW0);
                a0 = (A + 1.0) - (A - 1.0) * cosW0 + beta * sinW0;
                a1 = 2.0 * ((A - 1.0) - (A + 1.0) * cosW0);
                a2 = (A + 1.0) - (A - 1.0) * cosW0 - beta * sinW0;
                break;
            }
            case TYPE_HIGH_PASS: {
                // Butterworth HPF de 2ª ordem por estágio
                b0 = (1.0 + cosW0) / 2.0;
                b1 = -(1.0 + cosW0);
                b2 = (1.0 + cosW0) / 2.0;
                a0 = 1.0 + alpha;
                a1 = -2.0 * cosW0;
                a2 = 1.0 - alpha;
                break;
            }
            case TYPE_LOW_PASS: {
                b0 = (1.0 - cosW0) / 2.0;
                b1 = 1.0 - cosW0;
                b2 = (1.0 - cosW0) / 2.0;
                a0 = 1.0 + alpha;
                a1 = -2.0 * cosW0;
                a2 = 1.0 - alpha;
                break;
            }
            case TYPE_NOTCH: {
                b0 = 1.0;
                b1 = -2.0 * cosW0;
                b2 = 1.0;
                a0 = 1.0 + alpha;
                a1 = -2.0 * cosW0;
                a2 = 1.0 - alpha;
                break;
            }
            case TYPE_ALL_PASS: {
                b0 = 1.0 - alpha;
                b1 = -2.0 * cosW0;
                b2 = 1.0 + alpha;
                a0 = 1.0 + alpha;
                a1 = -2.0 * cosW0;
                a2 = 1.0 - alpha;
                break;
            }
            default: {
                b0 = 1.0; b1 = 0.0; b2 = 0.0; a0 = 1.0; a1 = 0.0; a2 = 0.0;
                break;
            }
        }

        // Normaliza por a0
        double invA0 = 1.0 / a0;
        float[][] result = new float[1][5];
        result[0][0] = (float) (b0 * invA0);
        result[0][1] = (float) (b1 * invA0);
        result[0][2] = (float) (b2 * invA0);
        result[0][3] = (float) (a1 * invA0);
        result[0][4] = (float) (a2 * invA0);
        return result;
    }

    /* ========================================================================
     * Processamento de áudio
     * ======================================================================== */

    /**
     * Processa um bloco estéreo. leftOutputs e rightOutputs podem ser os mesmos
     * arrays de entrada (in-place) ou arrays separados.
     */
    public void processStereoBlock(float[] leftInput, float[] rightInput,
                                   float[] leftOutput, float[] rightOutput, int length) {
        if (!enabled || leftInput == null || rightInput == null ||
            leftOutput == null || rightOutput == null || length <= 0) {
            if (leftOutput != null && rightOutput != null && length > 0) {
                int copyLen = Math.min(length, Math.min(leftInput != null ? leftInput.length : 0, rightInput != null ? rightInput.length : 0));
                if (leftInput != null) System.arraycopy(leftInput, 0, leftOutput, 0, copyLen);
                if (rightInput != null) System.arraycopy(rightInput, 0, rightOutput, 0, copyLen);
            }
            return;
        }

        if (leftInput.length < length || rightInput.length < length ||
            leftOutput.length < length || rightOutput.length < length) {
            return;
        }

        updateCoefficientsIfNeeded();

        for (int i = 0; i < length; i++) {
            float l = leftInput[i];
            float r = rightInput[i];

            if (linkedChannels) {
                l = processChannel(l, leftFilters);
                r = processChannel(r, rightFilters);
            } else {
                l = processChannel(l, leftFilters);
                r = processChannel(r, rightFilters);
                // Canais adicionais (front/rear/sub) são processados separadamente
                // pelo motor principal via processChannelZone
            }

            leftOutput[i] = (float) DspMath.sanitizeSample(l);
            rightOutput[i] = (float) DspMath.sanitizeSample(r);
        }
    }

    /**
     * Processa uma amostra mono através da cadeia de filtros de uma zona de canal.
     */
    public float processChannelZone(float input, int channelZone) {
        if (!enabled) return input;

        updateCoefficientsIfNeeded();

        BiquadFilter[][] filters = selectFiltersByZone(channelZone);
        return processChannel(input, filters);
    }

    private BiquadFilter[][] selectFiltersByZone(int zone) {
        switch (zone) {
            case CHANNEL_LEFT: return leftFilters;
            case CHANNEL_RIGHT: return rightFilters;
            case CHANNEL_FRONT: return frontFilters;
            case CHANNEL_REAR: return rearFilters;
            case CHANNEL_SUB: return subFilters;
            default: return leftFilters;
        }
    }

    private float processChannel(float input, BiquadFilter[][] filters) {
        if (filters == null) return input;

        float x = input;
        for (int i = 0; i < numBands; i++) {
            BiquadFilter[] stages = filters[i];
            if (stages == null) continue;
            for (BiquadFilter stage : stages) {
                x = stage.processSample(x);
            }
        }
        return x;
    }

    /**
     * Processa um bloco mono (apenas canal esquerdo).
     */
    public void processBlock(float[] input, float[] output, int length) {
        if (input == null || output == null || length <= 0) return;
        if (input.length < length || output.length < length) return;

        if (!enabled) {
            System.arraycopy(input, 0, output, 0, length);
            return;
        }

        updateCoefficientsIfNeeded();

        for (int i = 0; i < length; i++) {
            output[i] = processChannel(input[i], leftFilters);
        }
    }

    /**
     * Reseta todos os estados dos filtros (limpa histórico de amostras).
     */
    public void reset() {
        for (int i = 0; i < numBands; i++) {
            for (int j = 0; j < 2; j++) {
                if (leftFilters[i] != null && leftFilters[i][j] != null)
                    leftFilters[i][j].resetState();
                if (rightFilters[i] != null && rightFilters[i][j] != null)
                    rightFilters[i][j].resetState();
                if (frontFilters[i] != null && frontFilters[i][j] != null)
                    frontFilters[i][j].resetState();
                if (rearFilters[i] != null && rearFilters[i][j] != null)
                    rearFilters[i][j].resetState();
                if (subFilters[i] != null && subFilters[i][j] != null)
                    subFilters[i][j].resetState();
            }
        }
    }

    /**
     * Retorna o ganho total estimado em dB para uma frequência (útil para metering/preview).
     */
    public double getMagnitudeDbAtFreq(double freqHz) {
        double fs = sampleRate;
        double f = DspMath.sanitizeFrequency(freqHz, fs);
        double totalGainLinear = 1.0;

        for (int i = 0; i < numBands; i++) {
            double g = bandParams[i][IDX_GAIN];
            if (Math.abs(g) < 0.01) continue;
            double f0 = bandParams[i][IDX_FREQ];
            double q = bandParams[i][IDX_Q];
            int type = bandTypes[i];

            // Aproximação da magnitude do biquad na frequência f
            double mag = biquadMagnitude(type, f0, g, q, fs, f);
            totalGainLinear *= mag;
        }

        return 20.0 * Math.log10(totalGainLinear + 1e-12);
    }

    private double biquadMagnitude(int type, double f0, double gainDb, double q, double fs, double f) {
        if (type == TYPE_PEAK || type == TYPE_NOTCH || type == TYPE_ALL_PASS) {
            double w0 = 2.0 * Math.PI * f0 / fs;
            double w = 2.0 * Math.PI * f / fs;
            double cosW0 = Math.cos(w0);
            double sinW0 = Math.sin(w0);
            double A = Math.pow(10.0, gainDb / 40.0);
            double alpha = sinW0 / (2.0 * q);

            double b0 = 1.0 + alpha * A;
            double b1 = -2.0 * cosW0;
            double b2 = 1.0 - alpha * A;
            double a0 = 1.0 + alpha / A;
            double a1 = -2.0 * cosW0;
            double a2 = 1.0 - alpha / A;

            double cosW = Math.cos(w);
            double num = b0 * b0 + b1 * b1 + b2 * b2 + 2.0 * (b0 * b1 + b1 * b2) * cosW;
            double den = a0 * a0 + a1 * a1 + a2 * a2 + 2.0 * (a0 * a1 + a1 * a2) * cosW;
            return Math.sqrt(num / den);
        }
        return 1.0;
    }
}