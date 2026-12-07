package br.com.carteiraclara.infra.cotacoes;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Testa a escolha da fonte de cotações: CoinGecko (padrão) ou mock. */
class CoinGeckoConfigTest {

    private final CoinGeckoConfig config = new CoinGeckoConfig();

    @Test
    void porPadraoUsaACoinGeckoComCache() {
        var provedor = config.provedorDeCotacoes(
                "https://api.coingecko.com/api/v3", "", 60, "coingecko");

        assertThat(provedor).isInstanceOf(CotacoesEmCache.class);
    }

    @Test
    void comFonteMockUsaOsPrecosFicticios() {
        var provedor = config.provedorDeCotacoes(
                "https://api.coingecko.com/api/v3", "", 60, "mock");

        assertThat(provedor).isInstanceOf(CotacoesFicticias.class);
    }
}