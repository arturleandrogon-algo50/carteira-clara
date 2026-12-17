package br.com.carteiraclara.infra.cotacoes;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import br.com.carteiraclara.domain.Ativo;
import br.com.carteiraclara.domain.Cotacao;
import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/**
 * Modo mock: preços fixos, sem internet e sem chave.
 *
 * <p>Os valores ficam próximos do mercado de dezembro de 2026, mas NÃO são
 * cotações reais e não mudam. Servem para rodar e demonstrar o projeto.
 *
 * <p>A hora da cotação é a do momento da consulta, como numa fonte real. Por
 * isso estes preços não devem ser gravados no histórico: pareceriam reais.
 */
class CotacoesFicticias implements ProvedorDeCotacoes {

    /** Preço fictício de 1 unidade, em reais, por símbolo. */
    static final Map<String, BigDecimal> PRECOS = Map.of(
            "BTC", new BigDecimal("310000"),
            "ETH", new BigDecimal("9800"));

    private final Clock relogio;

    CotacoesFicticias(Clock relogio) {
        this.relogio = relogio;
    }

    @Override
    public Map<String, BigDecimal> precosEmReais(Set<Ativo> ativos) {
        var precos = new HashMap<String, BigDecimal>();
        for (var ativo : ativos) {
            var preco = PRECOS.get(ativo.simbolo());
            if (preco != null) {
                precos.put(ativo.simbolo(), preco);
            }
        }
        return precos;
    }

    @Override
    public Map<String, Cotacao> cotacoesEmReais(Set<Ativo> ativos) {
        var agora = relogio.instant();
        var cotacoes = new HashMap<String, Cotacao>();
        for (var ativo : ativos) {
            var preco = PRECOS.get(ativo.simbolo());
            if (preco != null) {
                cotacoes.put(ativo.simbolo(), new Cotacao(ativo, preco, agora));
            }
        }
        return cotacoes;
    }
}