package br.com.carteiraclara.infra.cotacoes;

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/**
 * Monta o provedor de cotações: o adaptador da CoinGecko, com o endereço e a
 * chave do application.yml, "embrulhado" no cache.
 * A chave vai no cabeçalho x-cg-demo-api-key (plano Demo, gratuito).
 * Sem chave, o cabeçalho não é enviado e a CoinGecko responde com limite menor.
 */
@Configuration
class CoinGeckoConfig {

    static final String CABECALHO_CHAVE = "x-cg-demo-api-key";

    @Bean
    ProvedorDeCotacoes provedorDeCotacoes(
            @Value("${coingecko.url-base}") String urlBase,
            @Value("${coingecko.chave}") String chave,
            @Value("${coingecko.cache-segundos:60}") long cacheSegundos) {
        var http = RestClient.builder().baseUrl(urlBase);
        if (!chave.isBlank()) {
            http.defaultHeader(CABECALHO_CHAVE, chave);
        }
        var coinGecko = new CoinGeckoProvedorDeCotacoes(http.build());
        return new CotacoesEmCache(coinGecko, Duration.ofSeconds(cacheSegundos), Clock.systemUTC());
    }
}