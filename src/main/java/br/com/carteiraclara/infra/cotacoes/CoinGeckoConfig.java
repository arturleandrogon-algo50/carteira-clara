package br.com.carteiraclara.infra.cotacoes;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/**
 * Monta o adaptador da CoinGecko com o endereço e a chave do application.yml.
 * A chave vai no cabeçalho x-cg-demo-api-key (plano Demo, gratuito).
 * Sem chave, o cabeçalho não é enviado e a CoinGecko responde com limite menor.
 */
@Configuration
class CoinGeckoConfig {

    static final String CABECALHO_CHAVE = "x-cg-demo-api-key";

    @Bean
    ProvedorDeCotacoes provedorDeCotacoes(
            @Value("${coingecko.url-base}") String urlBase,
            @Value("${coingecko.chave}") String chave) {
        var http = RestClient.builder().baseUrl(urlBase);
        if (!chave.isBlank()) {
            http.defaultHeader(CABECALHO_CHAVE, chave);
        }
        return new CoinGeckoProvedorDeCotacoes(http.build());
    }
}