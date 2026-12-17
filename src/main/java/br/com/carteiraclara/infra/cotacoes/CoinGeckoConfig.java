package br.com.carteiraclara.infra.cotacoes;

import java.time.Clock;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/**
 * Monta o provedor de cotações, escolhido pela propriedade cotacoes.fonte:
 * <ul>
 *   <li>coingecko (padrão): o adaptador da CoinGecko, com endereço e chave do
 *       application.yml, "embrulhado" no cache;</li>
 *   <li>mock: preços fixos e fictícios, sem internet e sem chave.</li>
 * </ul>
 * A chave vai no cabeçalho x-cg-demo-api-key (plano Demo, gratuito).
 */
@Configuration
class CoinGeckoConfig {

    private static final Logger log = LoggerFactory.getLogger(CoinGeckoConfig.class);

    static final String CABECALHO_CHAVE = "x-cg-demo-api-key";

    @Bean
    ProvedorDeCotacoes provedorDeCotacoes(
            @Value("${coingecko.url-base}") String urlBase,
            @Value("${coingecko.chave}") String chave,
            @Value("${coingecko.cache-segundos:60}") long cacheSegundos,
            @Value("${cotacoes.fonte:coingecko}") String fonte) {
        if ("mock".equalsIgnoreCase(fonte.trim())) {
            log.warn("Modo mock ativo: preços fictícios, NÃO são cotações reais.");
            return new CotacoesFicticias(Clock.systemUTC());
        }
        var http = RestClient.builder().baseUrl(urlBase);
        if (!chave.isBlank()) {
            http.defaultHeader(CABECALHO_CHAVE, chave);
        }
        var coinGecko = new CoinGeckoProvedorDeCotacoes(http.build());
        return new CotacoesEmCache(coinGecko, Duration.ofSeconds(cacheSegundos), Clock.systemUTC());
    }
}