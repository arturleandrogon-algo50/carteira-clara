package br.com.carteiraclara.infra.cotacoes;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.carteiraclara.domain.Ativo;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Testa o modo mock: preços fixos, sem internet. */
class CotacoesFicticiasTest {

    private final CotacoesFicticias mock = new CotacoesFicticias();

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
}