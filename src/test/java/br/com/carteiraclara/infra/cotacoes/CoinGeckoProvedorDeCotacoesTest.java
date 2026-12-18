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
        coingecko.expect(requestTo(URL_COM_HORA))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":-350000,\"last_updated_at\":1797534000},"
                                + "\"ethereum\":{\"brl\":18000,\"last_updated_at\":1797534000}}",
                        MediaType.APPLICATION_JSON));

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).containsOnlyKeys("ETH");
        coingecko.verify();
    }

    @Test
    void precoZeroFicaDeFora() {
        coingecko.expect(requestTo(URL_COM_HORA))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":0,\"last_updated_at\":1797534000},"
                                + "\"ethereum\":{\"brl\":18000,\"last_updated_at\":1797534000}}",
                        MediaType.APPLICATION_JSON));

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).containsOnlyKeys("ETH");
        coingecko.verify();
    }

    @Test
    void limiteDeChamadasEstouradoDevolveVazioSemQuebrar() {
        coingecko.expect(requestTo(URL_COM_HORA))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).isEmpty();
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
        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.cripto("XYZ", "Xyz")));

        assertThat(cotacoes).isEmpty();
        coingecko.verify(); // nenhuma chamada era esperada, e nenhuma aconteceu
    }

    // ---- Preço com a hora (cotacoesEmReais) ----

    private static final String URL_COM_HORA = URL_PRECOS + "&include_last_updated_at=true";

    @Test
    void trazOPrecoComAHoraInformadaPelaCoinGecko() {
        // 1797534000 = 17/12/2026 às 19:00 UTC (16:00 em Brasília)
        coingecko.expect(requestTo(URL_COM_HORA))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":350000.5,\"last_updated_at\":1797534000}}",
                        MediaType.APPLICATION_JSON));

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).containsOnlyKeys("BTC");
        assertThat(cotacoes.get("BTC").ativo()).isEqualTo(Ativo.BITCOIN);
        assertThat(cotacoes.get("BTC").precoEmReais()).isEqualByComparingTo("350000.5");
        assertThat(cotacoes.get("BTC").cotadoEm()).isEqualTo("2026-12-17T19:00:00Z");
        coingecko.verify();
    }

    @Test
    void precoSemHoraFicaDeFora() {
        coingecko.expect(requestTo(URL_COM_HORA))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":350000},"
                                + "\"ethereum\":{\"brl\":18000,\"last_updated_at\":1797534000}}",
                        MediaType.APPLICATION_JSON));

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).containsOnlyKeys("ETH");
        coingecko.verify();
    }

   @Test
    void horaZeroFicaDeForaSemDerrubarOsOutros() {
        // hora 0 seria 01/01/1970: a CoinGecko mandou uma hora inválida
        coingecko.expect(requestTo(URL_COM_HORA))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":350000,\"last_updated_at\":0},"
                                + "\"ethereum\":{\"brl\":18000,\"last_updated_at\":1797534000}}",
                        MediaType.APPLICATION_JSON));

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).containsOnlyKeys("ETH");
        coingecko.verify();
    }

    @Test
    void horaEmMilissegundosFicaDeFora() {
        // a hora vem em segundos; em milissegundos viraria o ano 58931
        coingecko.expect(requestTo(URL_COM_HORA))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":350000,\"last_updated_at\":1797534000000},"
                                + "\"ethereum\":{\"brl\":18000,\"last_updated_at\":1797534000}}",
                        MediaType.APPLICATION_JSON));

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).containsOnlyKeys("ETH");
        coingecko.verify();
    }

    @Test
    void horaAntigaDemaisFicaDeFora() {
        // 1 segundo depois de 01/01/1970: passa de zero, mas não é uma hora real
        coingecko.expect(requestTo(URL_COM_HORA))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":350000,\"last_updated_at\":1},"
                                + "\"ethereum\":{\"brl\":18000,\"last_updated_at\":1797534000}}",
                        MediaType.APPLICATION_JSON));

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).containsOnlyKeys("ETH");
        coingecko.verify();
    }

    @Test
    void precoQueACotacaoRecusaNaoDerrubaOsOutros() {
        // 1e20 passa do limite do banco: a Cotacao recusa com erro
        coingecko.expect(requestTo(URL_COM_HORA))
                .andRespond(withSuccess(
                        "{\"bitcoin\":{\"brl\":1e20,\"last_updated_at\":1797534000},"
                                + "\"ethereum\":{\"brl\":18000,\"last_updated_at\":1797534000}}",
                        MediaType.APPLICATION_JSON));

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).containsOnlyKeys("ETH");
        coingecko.verify();
    }

    @Test
    void falhaDaCoinGeckoTambemDevolveVazioNasCotacoesComHora() {
        coingecko.expect(requestTo(URL_COM_HORA)).andRespond(withServerError());

        var cotacoes = provedor.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).isEmpty();
        coingecko.verify();
    }
}