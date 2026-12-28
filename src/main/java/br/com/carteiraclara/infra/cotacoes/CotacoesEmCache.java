package br.com.carteiraclara.infra.cotacoes;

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
 * Guarda as cotações por um tempo curto para não chamar a fonte (CoinGecko) a
 * cada consulta. É um "embrulho" (padrão Decorator): também é um
 * {@link ProvedorDeCotacoes} e só repassa para a fonte o que não tem guardado.
 *
 * <p>Cotação vencida não é usada. Se a fonte falhar, nada é guardado e o ativo
 * fica sem preço, como já acontecia sem o cache.
 */
class CotacoesEmCache implements ProvedorDeCotacoes {

    /**
     * Uma cotação e o momento em que ela foi buscada na fonte. A validade conta
     * desde a busca: a hora da cotação é a da CoinGecko e pode ser mais antiga.
     */
    private record CotacaoGuardada(Cotacao cotacao, Instant buscadaEm) {}

    private final ProvedorDeCotacoes fonte;
    private final Duration validade;
    private final Clock relogio;
    private final Map<String, CotacaoGuardada> cotacoesGuardadas = new ConcurrentHashMap<>();

    CotacoesEmCache(ProvedorDeCotacoes fonte, Duration validade, Clock relogio) {
        this.fonte = fonte;
        this.validade = validade;
        this.relogio = relogio;
    }

    @Override
    public Map<String, Cotacao> cotacoesEmReais(Set<Ativo> ativos) {
        var agora = relogio.instant();
        var cotacoes = new HashMap<String, Cotacao>();
        var faltando = new HashSet<Ativo>();

        // 1) o que já está guardado e ainda vale, sai do cache
        for (var ativo : ativos) {
            var guardada = cotacoesGuardadas.get(ativo.simbolo());
            if (guardada != null && aindaVale(guardada.buscadaEm(), agora)) {
                cotacoes.put(ativo.simbolo(), guardada.cotacao());
            } else {
                faltando.add(ativo);
            }
        }

        // 2) só o que falta vai para a fonte. Se, enquanto a gente esperava,
        //    outra consulta guardou uma cotação mais nova, a mais nova vence (C-05).
        if (!faltando.isEmpty()) {
            fonte.cotacoesEmReais(faltando).forEach((simbolo, cotacao) -> {
                var vencedora = cotacoesGuardadas.merge(simbolo, new CotacaoGuardada(cotacao, agora),
                        CotacoesEmCache::maisNova);
                cotacoes.put(simbolo, vencedora.cotacao());
            });
        }
        return cotacoes;
    }

    /** Entre a cotação já guardada e a que está chegando, fica a buscada por último. */
    private static CotacaoGuardada maisNova(CotacaoGuardada guardada, CotacaoGuardada chegando) {
        return chegando.buscadaEm().isBefore(guardada.buscadaEm()) ? guardada : chegando;
    }

    private boolean aindaVale(Instant buscadaEm, Instant agora) {
        return agora.isBefore(buscadaEm.plus(validade));
    }
}