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
 * <p>Devolve o preço de 1 unidade em reais, por símbolo (ex.: "BTC").
 * Se a fonte falhar (fora do ar, limite de chamadas), o ativo simplesmente
 * não aparece no mapa: o provedor nunca lança exceção por falha da fonte.
 */
public interface ProvedorDeCotacoes {

    Map<String, BigDecimal> precosEmReais(Set<Ativo> ativos);
}