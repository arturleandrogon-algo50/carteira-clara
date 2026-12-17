package br.com.carteiraclara.domain;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * Porta de saída: de onde vêm os preços atuais dos ativos.
 *
 * <p>O domínio não sabe se o preço vem da CoinGecko, de outra API ou de um
 * teste. Quem implementa fica em infra.
 *
 * <p>Se a fonte falhar (fora do ar, limite de chamadas), o ativo simplesmente
 * não aparece no mapa: o provedor nunca lança exceção por falha da fonte.
 */
public interface ProvedorDeCotacoes {

    /** Preço de 1 unidade em reais, por símbolo (ex.: "BTC"). Será trocado por cotacoesEmReais. */
    Map<String, BigDecimal> precosEmReais(Set<Ativo> ativos);

    /**
     * Preço de 1 unidade em reais com a hora informada pela fonte, por símbolo.
     * Preço sem hora fica de fora do mapa, como se a fonte não tivesse o preço.
     *
     * <p>Provisório: o "default" sai quando todos os provedores tiverem este método.
     */
    default Map<String, Cotacao> cotacoesEmReais(Set<Ativo> ativos) {
        throw new UnsupportedOperationException("Este provedor ainda não informa a hora da cotação");
    }
}