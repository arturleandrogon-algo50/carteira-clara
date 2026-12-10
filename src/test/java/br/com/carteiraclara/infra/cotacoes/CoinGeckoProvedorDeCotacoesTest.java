package br.com.carteiraclara.infra.cotacoes;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.web.client.RestClient;

import br.com.carteiraclara.domain.Ativo;

/** Testa o adaptador com uma CoinGecko de mentira (sem internet). */
class CoinGeckoProvedorDeCotacoesTest {

    private static final String URL_PRECOS =
            "https://coingecko.teste/simple/price?ids=bitcoin,ethereum&vs_currencies=brl";

    private MockRestServiceServer coingecko;
    private CoinGeckoProvedorDeCotacoes provedor;

    @BeforeEach
    void preparar() {
        var builder = RestClient.builder().baseUrl("https://coingecko.teste");
        coingecko = MockRestServiceServer.bindTo(builder).build();
        provedor = new CoinGeckoProvedorDeCotacoes(builder.build());
    }

    @Test
    void traduzOsIdsDaCoinGeckoParaOsNossosSimbolos() {
        coingecko.expect(requestTo(URL_PRECOS))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":350000.5},\"ethereum\":{\"brl\":18000}}",
                        MediaType.APPLICATION_JSON));

        var precos = provedor.precosEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(precos).hasSize(2);
        assertThat(precos.get("BTC")).isEqualByComparingTo("350000.5");
        assertThat(precos.get("ETH")).isEqualByComparingTo("18000");
        coingecko.verify();
    }

    @Test
    void ativoQueVeioSemPrecoFicaDeFora() {
        coingecko.expect(requestTo(URL_PRECOS))
                .andRespond(withSuccess("{\"bitcoin\":{\"brl\":350000}}", MediaType.APPLICATION_JSON));

        var precos = provedor.precosEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(precos).containsOnlyKeys("BTC");
        coingecko.verify();
    }

    @Test
    void precoNegativoFicaDeForaSemDerrubarOsOutros() {
        coingecko.expect(requestTo(URL_PRECOS))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":-350000},\"ethereum\":{\"brl\":18000}}",
                        MediaType.APPLICATION_JSON));

        var precos = provedor.precosEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(precos).containsOnlyKeys("ETH");
        coingecko.verify();
    }

    @Test
    void precoZeroFicaDeFora() {
        coingecko.expect(requestTo(URL_PRECOS))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":0},\"ethereum\":{\"brl\":18000}}",
                        MediaType.APPLICATION_JSON));

        var precos = provedor.precosEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(precos).containsOnlyKeys("ETH");
        coingecko.verify();
    }

    @Test
    void limiteDeChamadasEstouradoDevolveVazioSemQuebrar() {
        coingecko.expect(requestTo(URL_PRECOS))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        var precos = provedor.precosEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(precos).isEmpty();
        coingecko.verify();
    }

    @Test
    void coingeckoForaDoArDevolveVazioSemQuebrar() {
        coingecko.expect(requestTo(URL_PRECOS)).andRespond(withServerError());

        var precos = provedor.precosEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(precos).isEmpty();
        coingecko.verify();
    }

    @Test
    void ativoQueACoinGeckoNaoConheceNemGeraChamada() {
        var precos = provedor.precosEmReais(Set.of(Ativo.cripto("XYZ", "Xyz")));

        assertThat(precos).isEmpty();
        coingecko.verify(); // nenhuma chamada era esperada, e nenhuma aconteceu
    }
}