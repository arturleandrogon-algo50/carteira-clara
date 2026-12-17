package br.com.carteiraclara.domain;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

class CotacaoTest {

    private static final Instant HORA = Instant.parse("2026-12-16T18:00:00Z");

    @Test
    void guardaAtivoPrecoEHora() {
        var cotacao = new Cotacao(Ativo.BITCOIN, new BigDecimal("350000"), HORA);

        assertThat(cotacao.ativo()).isEqualTo(Ativo.BITCOIN);
        assertThat(cotacao.precoEmReais()).hasToString("350000.00000000");
        assertThat(cotacao.cotadoEm()).isEqualTo(HORA);
    }

    @Test
    void arredondaOPrecoPara8Casas() {
        var cotacao = new Cotacao(Ativo.BITCOIN, new BigDecimal("0.123456789"), HORA);

        assertThat(cotacao.precoEmReais()).hasToString("0.12345679");
    }

    @Test
    void recusaPrecoZero() {
        assertThatThrownBy(() -> new Cotacao(Ativo.BITCOIN, BigDecimal.ZERO, HORA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maior que zero");
    }

    @Test
    void recusaPrecoNegativo() {
        assertThatThrownBy(() -> new Cotacao(Ativo.BITCOIN, new BigDecimal("-1"), HORA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maior que zero");
    }

    @Test
    void recusaHoraNula() {
        assertThatThrownBy(() -> new Cotacao(Ativo.BITCOIN, BigDecimal.ONE, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("hora");
    }

    
    @Test
    void recusaPrecoGrandeDemaisParaOBanco() {
        // NUMERIC(28,8): no máximo 20 dígitos antes da vírgula
        assertThatThrownBy(() -> new Cotacao(Ativo.BITCOIN, new BigDecimal("1E20"), HORA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limite");
    }

    @Test
    void recusaPrecoMinusculoQueViraZeroAoArredondar() {
        assertThatThrownBy(() -> new Cotacao(Ativo.BITCOIN, new BigDecimal("0.000000001"), HORA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maior que zero");
    }
}