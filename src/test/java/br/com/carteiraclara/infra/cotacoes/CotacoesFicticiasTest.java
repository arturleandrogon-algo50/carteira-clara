package br.com.carteiraclara.infra.cotacoes;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

import br.com.carteiraclara.domain.Ativo;
import br.com.carteiraclara.domain.Cotacao;

/** Testa o modo mock: preços fixos, sem internet. */
class CotacoesFicticiasTest {

    private static final Instant AGORA = Instant.parse("2026-12-17T20:00:00Z");

    /** Relógio parado em AGORA, para o teste saber qual hora esperar. */
    private final CotacoesFicticias mock = new CotacoesFicticias(Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void devolvePrecosFixosDosAtivosDoCatalogo() {
        var precos = mock.precosEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(precos).isEqualTo(Map.of(
                "BTC", new BigDecimal("310000"),
                "ETH", new BigDecimal("9800")));
    }

    @Test
    void devolveSoOsAtivosPedidos() {
        var precos = mock.precosEmReais(Set.of(Ativo.BITCOIN));

        assertThat(precos).containsOnlyKeys("BTC");
    }

    @Test
    void ativoSemPrecoFicticioFicaDeFora() {
        var precos = mock.precosEmReais(Set.of(Ativo.cripto("XYZ", "Xyz")));

        assertThat(precos).isEmpty();
    }

    @Test
    void devolveACotacaoComAHoraAtual() {
        var cotacoes = mock.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).isEqualTo(Map.of(
                "BTC", new Cotacao(Ativo.BITCOIN, new BigDecimal("310000"), AGORA),
                "ETH", new Cotacao(Ativo.ETHEREUM, new BigDecimal("9800"), AGORA)));
    }

    @Test
    void ativoSemPrecoFicticioFicaDeForaDasCotacoes() {
        var cotacoes = mock.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.cripto("XYZ", "Xyz")));

        assertThat(cotacoes).containsOnlyKeys("BTC");
    }
}