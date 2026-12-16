package br.com.carteiraclara.domain;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

class PosicaoTest {

    private final Posicao meioEth = Posicao.de(Ativo.ETHEREUM, "0.5", "10000");

    @Test
    void calculaCustoTotal() {
        assertThat(meioEth.custoTotal()).isEqualTo(Dinheiro.de("5000.00"));
    }

    @Test
    void calculaValorAtual() {
        assertThat(meioEth.valorAtual(new BigDecimal("12000"))).isEqualTo(Dinheiro.de("6000.00"));
    }

    @Test
    void calculaLucro() {
        var lucro = meioEth.lucroOuPrejuizo(new BigDecimal("12000"));

        assertThat(lucro).isEqualTo(Dinheiro.de("1000.00"));
        assertThat(lucro.eNegativo()).isFalse();
    }

    @Test
    void calculaPrejuizo() {
        var prejuizo = meioEth.lucroOuPrejuizo(new BigDecimal("8000"));

        assertThat(prejuizo).isEqualTo(Dinheiro.de("-1000.00"));
        assertThat(prejuizo.eNegativo()).isTrue();
    }

    @Test
    void calculaVariacaoPercentual() {
                assertThat(meioEth.variacaoPercentual(new BigDecimal("12000"))).contains(new BigDecimal("20.00"));
        assertThat(meioEth.variacaoPercentual(new BigDecimal("8000"))).contains(new BigDecimal("-20.00"));
        assertThat(meioEth.variacaoPercentual(new BigDecimal("10000"))).contains(new BigDecimal("0.00"));
    }

    @Test
    void aceitaQuantidadeFracionadaDeCripto() {
        var poeira = Posicao.de(Ativo.BITCOIN, "0.00012345", "500000");

        assertThat(poeira.quantidade()).hasToString("0.00012345");
        assertThat(poeira.custoTotal()).isEqualTo(Dinheiro.de("61.72")); // 61,725 -> HALF_EVEN (2 é par)
    }

    @Test
    void quantidadeZeroNaoTemCustoNemVariacao() {
        var vazia = Posicao.de(Ativo.ETHEREUM, "0", "10000");

        assertThat(vazia.custoTotal()).isEqualTo(Dinheiro.zero());
        assertThat(vazia.lucroOuPrejuizo(new BigDecimal("12000"))).isEqualTo(Dinheiro.zero());
        assertThat(vazia.variacaoPercentual(new BigDecimal("12000"))).isEmpty();
    }

    @Test
    void moedaGanhadaTemLucroMasNaoTemVariacao() {
        var ganhada = Posicao.de(Ativo.ETHEREUM, "1", "0");

        assertThat(ganhada.lucroOuPrejuizo(new BigDecimal("12000"))).isEqualTo(Dinheiro.de("12000.00"));
        assertThat(ganhada.variacaoPercentual(new BigDecimal("12000"))).isEmpty();
    }

    @Test
    void precoAtualZeroDaPrejuizoTotal() {
        assertThat(meioEth.variacaoPercentual(BigDecimal.ZERO)).contains(new BigDecimal("-100.00"));
    }
    
    @Test
    void recusaQuantidadeNegativa() {
        assertThatThrownBy(() -> Posicao.de(Ativo.ETHEREUM, "-1", "10000"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("quantidade");
    }

    @Test
    void recusaPrecoMedioNegativo() {
        assertThatThrownBy(() -> Posicao.de(Ativo.ETHEREUM, "1", "-5"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("preço médio");
    }

    @Test
    void recusaPrecoAtualNegativo() {
        assertThatThrownBy(() -> meioEth.valorAtual(new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("preço atual");
    }

    @Test
    void recusaPrecoAtualNegativoMesmoComCustoZero() {
        var ganhada = Posicao.de(Ativo.ETHEREUM, "1", "0");

        assertThatThrownBy(() -> ganhada.variacaoPercentual(new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("preço atual");
    }

    @Test
    void recusaAtivoNulo() {
        assertThatThrownBy(() -> new Posicao(null, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("ativo");
    }

    @Test
    void recusaQuantidadeComMaisDe8Casas() {
        assertThatThrownBy(() -> Posicao.de(Ativo.BITCOIN, "0.000000001", "500000"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("casas decimais");
    }

    @Test
    void recusaPrecoMedioComMaisDe8Casas() {
        assertThatThrownBy(() -> Posicao.de(Ativo.BITCOIN, "1", "500000.123456789"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("casas decimais");
    }

    @Test
    void aceitaZerosSobrandoNoFinal() {
        var posicao = Posicao.de(Ativo.BITCOIN, "1.0000000000", "500000");

        assertThat(posicao.quantidade()).hasToString("1.00000000");
    }

    @Test
    void recusaQuantidadeGrandeDemaisParaOBanco() {
        // NUMERIC(28,8): no máximo 20 dígitos antes da vírgula
        assertThatThrownBy(() -> Posicao.de(Ativo.BITCOIN, "100000000000000000000", "1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limite");
    }

    @Test
    void aceitaOMaiorValorQueOBancoGuarda() {
        var posicao = Posicao.de(Ativo.BITCOIN, "99999999999999999999.99999999", "1");

        assertThat(posicao.quantidade()).hasToString("99999999999999999999.99999999");
    }
}