package br.com.carteiraclara.infra.cotacoes;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.Instant;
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
import br.com.carteiraclara.domain.Cotacao;
import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/**
 * Busca os preços atuais em reais na API da CoinGecko.
 *
 * <p>Se a CoinGecko falhar (fora do ar, limite de chamadas, resposta
 * estranha), registra um aviso no log e devolve um mapa vazio: a carteira
 * continua funcionando, só que sem os valores de mercado.
 *
 * <p>Preço inválido (zero, negativo ou, nas cotações, sem hora ou grande
 * demais) é descartado com aviso no log: o ativo fica "sem preço", em vez de
 * derrubar a consulta da carteira inteira.
 */
public class CoinGeckoProvedorDeCotacoes implements ProvedorDeCotacoes {

    private static final Logger log = LoggerFactory.getLogger(CoinGeckoProvedorDeCotacoes.class);

    /** Nosso símbolo -> id do ativo na CoinGecko. */
    private static final Map<String, String> IDS = Map.of(
            "BTC", "bitcoin",
            "ETH", "ethereum");

    /** Formato da resposta: {"bitcoin":{"brl":350000.0,"last_updated_at":1797534000}, ...} */
    private static final ParameterizedTypeReference<Map<String, Map<String, BigDecimal>>> RESPOSTA =
            new ParameterizedTypeReference<>() {};

    /** Faixa aceita para a hora, em segundos: de 01/01/2009 (ano em que o Bitcoin começou) até antes de 01/01/2100. */
    private static final BigDecimal HORA_MINIMA = new BigDecimal("1230768000");
    private static final BigDecimal HORA_MAXIMA = new BigDecimal("4102444800");
   
    private final RestClient http;

    CoinGeckoProvedorDeCotacoes(RestClient http) {
        this.http = http;
    }

    @Override
    public Map<String, BigDecimal> precosEmReais(Set<Ativo> ativos) {
        var ativoPorId = ativosPorId(ativos);
        var precos = new HashMap<String, BigDecimal>();
        buscar(ativoPorId, false).forEach((id, dados) -> {
            var ativo = ativoPorId.get(id);
            var preco = dados == null ? null : dados.get("brl");
            if (ativo == null || preco == null) {
                return;
            }
            if (preco.signum() <= 0) {
                log.warn("Preço inválido da CoinGecko para {}: {} (ignorado)", ativo.simbolo(), preco);
                return;
            }
            precos.put(ativo.simbolo(), preco);
        });
        return precos;
    }

    @Override
    public Map<String, Cotacao> cotacoesEmReais(Set<Ativo> ativos) {
        var ativoPorId = ativosPorId(ativos);
        var cotacoes = new HashMap<String, Cotacao>();
        buscar(ativoPorId, true).forEach((id, dados) -> {
            var ativo = ativoPorId.get(id);
            var preco = dados == null ? null : dados.get("brl");
            if (ativo == null || preco == null) {
                return;
            }
            var hora = dados.get("last_updated_at");
            if (hora == null) {
                log.warn("A CoinGecko mandou o preço de {} sem a hora (ignorado)", ativo.simbolo());
                return;
            }
            if (hora.compareTo(HORA_MINIMA) < 0 || hora.compareTo(HORA_MAXIMA) >= 0) {
                log.warn("Hora inválida da CoinGecko para {}: {} (ignorada)", ativo.simbolo(), hora);
                return;
            }

            try {
                // a hora vem em segundos contados desde 01/01/1970 (UTC)
                var cotadoEm = Instant.ofEpochSecond(hora.longValue());
                cotacoes.put(ativo.simbolo(), new Cotacao(ativo, preco, cotadoEm));
            } catch (IllegalArgumentException | DateTimeException erro) {
                log.warn("Cotação inválida da CoinGecko para {}: {} (ignorada)",
                        ativo.simbolo(), erro.getMessage());
            }
        });
        return cotacoes;
    }

    /** Id da CoinGecko -> nosso ativo. Ativo que a CoinGecko não conhece fica de fora. */
    private static Map<String, Ativo> ativosPorId(Set<Ativo> ativos) {
        // TreeMap deixa os ids em ordem alfabética: a URL sai sempre igual
        var ativoPorId = new TreeMap<String, Ativo>();
        for (var ativo : ativos) {
            var id = IDS.get(ativo.simbolo());
            if (id != null) {
                ativoPorId.put(id, ativo);
            }
        }
        return ativoPorId;
    }

    /** Faz a chamada. Sem ativos conhecidos, nem chama; se a CoinGecko falhar, devolve vazio. */
    private Map<String, Map<String, BigDecimal>> buscar(Map<String, Ativo> ativoPorId, boolean comHora) {
        if (ativoPorId.isEmpty()) {
            return Map.of();
        }
        try {
            var resposta = http.get()
                    .uri(uri -> {
                        uri.path("/simple/price")
                                .queryParam("ids", String.join(",", ativoPorId.keySet()))
                                .queryParam("vs_currencies", "brl");
                        if (comHora) {
                            uri.queryParam("include_last_updated_at", "true");
                        }
                        return uri.build();
                    })
                    .retrieve()
                    .body(RESPOSTA);
            return resposta == null ? Map.of() : resposta;
        } catch (RestClientException erro) {
            log.warn("Não foi possível buscar preços na CoinGecko: {}", erro.getMessage());
            return Map.of();
        }
    }
}