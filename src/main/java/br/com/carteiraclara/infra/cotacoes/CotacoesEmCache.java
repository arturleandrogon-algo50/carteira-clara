package br.com.carteiraclara.infra.cotacoes;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import br.com.carteiraclara.domain.Ativo;
import br.com.carteiraclara.domain.Cotacao;
import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/**
 * Guarda os preços por um tempo curto para não chamar a fonte (CoinGecko) a
 * cada consulta. É um "embrulho" (padrão Decorator): também é um
 * {@link ProvedorDeCotacoes} e só repassa para a fonte o que não tem guardado.
 *
 * <p>Preço vencido não é usado. Se a fonte falhar, nada é guardado e o ativo
 * fica sem preço, como já acontecia sem o cache.
 */
class CotacoesEmCache implements ProvedorDeCotacoes {

    /** Um preço e o momento em que ele foi buscado na fonte. */
    private record PrecoGuardado(BigDecimal preco, Instant buscadoEm) {}

    /**
     * Uma cotação e o momento em que ela foi buscada na fonte. A validade conta
     * desde a busca: a hora da cotação é a da CoinGecko e pode ser mais antiga.
     */
    private record CotacaoGuardada(Cotacao cotacao, Instant buscadaEm) {}

    private final ProvedorDeCotacoes fonte;
    private final Duration validade;
    private final Clock relogio;
    private final Map<String, PrecoGuardado> guardados = new ConcurrentHashMap<>();
    private final Map<String, CotacaoGuardada> cotacoesGuardadas = new ConcurrentHashMap<>();

    CotacoesEmCache(ProvedorDeCotacoes fonte, Duration validade, Clock relogio) {
        this.fonte = fonte;
        this.validade = validade;
        this.relogio = relogio;
    }

    @Override
    public Map<String, BigDecimal> precosEmReais(Set<Ativo> ativos) {
        var agora = relogio.instant();
        var precos = new HashMap<String, BigDecimal>();
        var faltando = new HashSet<Ativo>();

        // 1) o que já está guardado e ainda vale, sai do cache
        for (var ativo : ativos) {
            var guardado = guardados.get(ativo.simbolo());
            if (guardado != null && aindaVale(guardado.buscadoEm(), agora)) {
                precos.put(ativo.simbolo(), guardado.preco());
            } else {
                faltando.add(ativo);
            }
        }

        // 2) só o que falta vai para a fonte. Se, enquanto a gente esperava,
        //    outra consulta guardou um preço mais novo, o mais novo vence (C-05).
        if (!faltando.isEmpty()) {
            fonte.precosEmReais(faltando).forEach((simbolo, preco) -> {
                var vencedor = guardados.merge(simbolo, new PrecoGuardado(preco, agora),
                        CotacoesEmCache::maisNovo);
                precos.put(simbolo, vencedor.preco());
            });
        }
        return precos;
    }

    @Override
    public Map<String, Cotacao> cotacoesEmReais(Set<Ativo> ativos) {
        var agora = relogio.instant();
        var cotacoes = new HashMap<String, Cotacao>();
        var faltando = new HashSet<Ativo>();

        // os mesmos dois passos do precosEmReais, agora com a cotação completa
        for (var ativo : ativos) {
            var guardada = cotacoesGuardadas.get(ativo.simbolo());
            if (guardada != null && aindaVale(guardada.buscadaEm(), agora)) {
                cotacoes.put(ativo.simbolo(), guardada.cotacao());
            } else {
                faltando.add(ativo);
            }
        }

        if (!faltando.isEmpty()) {
            fonte.cotacoesEmReais(faltando).forEach((simbolo, cotacao) -> {
                var vencedora = cotacoesGuardadas.merge(simbolo, new CotacaoGuardada(cotacao, agora),
                        CotacoesEmCache::maisNova);
                cotacoes.put(simbolo, vencedora.cotacao());
            });
        }
        return cotacoes;
    }

    /** Entre o preço já guardado e o que está chegando, fica o buscado por último. */
    private static PrecoGuardado maisNovo(PrecoGuardado guardado, PrecoGuardado chegando) {
        return chegando.buscadoEm().isBefore(guardado.buscadoEm()) ? guardado : chegando;
    }

    /** A mesma regra para a cotação: fica a buscada por último. */
    private static CotacaoGuardada maisNova(CotacaoGuardada guardada, CotacaoGuardada chegando) {
        return chegando.buscadaEm().isBefore(guardada.buscadaEm()) ? guardada : chegando;
    }

    private boolean aindaVale(Instant buscadoEm, Instant agora) {
        return agora.isBefore(buscadoEm.plus(validade));
    }
}