package br.com.carteiraclara.infra.cotacoes;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import br.com.carteiraclara.domain.Ativo;
import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/**
 * Busca os preços atuais em reais na API da CoinGecko.
 *
 * <p>Se a CoinGecko falhar (fora do ar, limite de chamadas, resposta
 * estranha), registra um aviso no log e devolve um mapa vazio: a carteira
 * continua funcionando, só que sem os valores de mercado.
 *
 * <p>Preço zero ou negativo é descartado (com aviso no log): o ativo fica
 * "sem preço", em vez de derrubar a consulta da carteira inteira.
 */
public class CoinGeckoProvedorDeCotacoes implements ProvedorDeCotacoes {

    private static final Logger log = LoggerFactory.getLogger(CoinGeckoProvedorDeCotacoes.class);

    /** Nosso símbolo -> id do ativo na CoinGecko. */
    private static final Map<String, String> IDS = Map.of(
            "BTC", "bitcoin",
            "ETH", "ethereum");

    /** Formato da resposta: {"bitcoin":{"brl":350000.0}, ...} */
    private static final ParameterizedTypeReference<Map<String, Map<String, BigDecimal>>> RESPOSTA =
            new ParameterizedTypeReference<>() {};

    private final RestClient http;

    CoinGeckoProvedorDeCotacoes(RestClient http) {
        this.http = http;
    }

    @Override
    public Map<String, BigDecimal> precosEmReais(Set<Ativo> ativos) {
        // TreeMap deixa os ids em ordem alfabética: a URL sai sempre igual
        var simboloPorId = new TreeMap<String, String>();
        for (var ativo : ativos) {
            var id = IDS.get(ativo.simbolo());
            if (id != null) {
                simboloPorId.put(id, ativo.simbolo());
            }
        }
        if (simboloPorId.isEmpty()) {
            return Map.of();
        }

        try {
            var resposta = http.get()
                    .uri(uri -> uri.path("/simple/price")
                            .queryParam("ids", String.join(",", simboloPorId.keySet()))
                            .queryParam("vs_currencies", "brl")
                            .build())
                    .retrieve()
                    .body(RESPOSTA);
            return traduzir(resposta, simboloPorId);
        } catch (RestClientException erro) {
            log.warn("Não foi possível buscar preços na CoinGecko: {}", erro.getMessage());
            return Map.of();
        }
    }

    /** Volta dos ids da CoinGecko ("bitcoin") para os nossos símbolos ("BTC"). */
    private static Map<String, BigDecimal> traduzir(
            Map<String, Map<String, BigDecimal>> resposta, Map<String, String> simboloPorId) {
        var precos = new HashMap<String, BigDecimal>();
        if (resposta == null) {
            return precos;
        }
        resposta.forEach((id, moedas) -> {
            var simbolo = simboloPorId.get(id);
            var preco = moedas == null ? null : moedas.get("brl");
            if (simbolo == null || preco == null) {
                return;
            }
            if (preco.signum() <= 0) {
                log.warn("Preço inválido da CoinGecko para {}: {} (ignorado)", simbolo, preco);
                return;
            }
            precos.put(simbolo, preco);
        });
        return precos;
    }
}