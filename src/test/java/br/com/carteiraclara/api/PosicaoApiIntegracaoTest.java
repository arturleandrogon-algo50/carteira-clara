package br.com.carteiraclara.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Teste de integração: sobe a aplicação inteira, com um PostgreSQL de verdade
 * rodando no Docker, e chama a API pelo HTTP, como um cliente real faria.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PosicaoApiIntegracaoTest {

    /** O banco do teste: um PostgreSQL 17 novo, criado e apagado a cada execução. */
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    /** A porta que o Spring sorteou para a aplicação neste teste. */
    @Value("${local.server.port}")
    int porta;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void registraUmaPosicaoEDepoisConsultaACarteiraNoBancoReal() throws Exception {
        // 1) POST: registra 0,5 BTC comprado a R$ 300.000
        var post = HttpRequest.newBuilder(URI.create(url("/api/posicoes")))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"simbolo\":\"BTC\",\"quantidade\":0.5,\"precoMedio\":300000}"))
                .build();
        var respostaPost = http.send(post, HttpResponse.BodyHandlers.ofString());

        assertThat(respostaPost.statusCode()).isEqualTo(201);
        assertThat(respostaPost.body()).contains("\"simbolo\":\"BTC\"", "\"nome\":\"Bitcoin\"");

        // 2) GET: consulta a carteira com o BTC valendo R$ 350.000
        var get = HttpRequest.newBuilder(URI.create(url("/api/posicoes?BTC=350000"))).GET().build();
        var respostaGet = http.send(get, HttpResponse.BodyHandlers.ofString());

        assertThat(respostaGet.statusCode()).isEqualTo(200);
        assertThat(respostaGet.body())
                .contains("\"simbolo\":\"BTC\"", "\"ativosSemPreco\":[]")
                .containsPattern("\"lucroOuPrejuizo\":25000(\\.0+)?[,}]");
    }

    @Test
    void ativoForaDoCatalogoRecebeErro400() throws Exception {
        var post = HttpRequest.newBuilder(URI.create(url("/api/posicoes")))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"simbolo\":\"XYZ\",\"quantidade\":1,\"precoMedio\":10}"))
                .build();
        var resposta = http.send(post, HttpResponse.BodyHandlers.ofString());

        assertThat(resposta.statusCode()).isEqualTo(400);
        assertThat(resposta.body()).contains("Ativo fora do catálogo: XYZ");
    }

    private String url(String caminho) {
        return "http://localhost:" + porta + caminho;
    }
}