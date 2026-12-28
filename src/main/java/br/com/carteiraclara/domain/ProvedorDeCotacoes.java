package br.com.carteiraclara.domain;

import java.util.Map;
import java.util.Set;

/**
 * Porta de saída: de onde vêm as cotações atuais dos ativos.
 *
 * <p>O domínio não sabe se a cotação vem da CoinGecko, de outra API ou de um
 * teste. Quem implementa fica em infra.
 *
 * <p>Se a fonte falhar (fora do ar, limite de chamadas), o ativo simplesmente
 * não aparece no mapa: o provedor nunca lança exceção por falha da fonte.
 */
public interface ProvedorDeCotacoes {

    /**
     * Preço de 1 unidade em reais com a hora informada pela fonte, por símbolo (ex.: "BTC").
     * Preço sem hora fica de fora do mapa, como se a fonte não tivesse o preço.
     */
    Map<String, Cotacao> cotacoesEmReais(Set<Ativo> ativos);
}