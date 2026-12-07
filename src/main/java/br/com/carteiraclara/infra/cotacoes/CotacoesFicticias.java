package br.com.carteiraclara.infra.cotacoes;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import br.com.carteiraclara.domain.Ativo;
import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/**
 * Modo mock: preços fixos, sem internet e sem chave.
 *
 * <p>Os valores ficam próximos do mercado de dezembro de 2026, mas NÃO são
 * cotações reais e não mudam. Servem para rodar e demonstrar o projeto.
 */
class CotacoesFicticias implements ProvedorDeCotacoes {

    /** Preço fictício de 1 unidade, em reais, por símbolo. */
    static final Map<String, BigDecimal> PRECOS = Map.of(
            "BTC", new BigDecimal("310000"),
            "ETH", new BigDecimal("9800"));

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
}