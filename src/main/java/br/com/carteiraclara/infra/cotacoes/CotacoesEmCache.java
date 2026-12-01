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

    private final ProvedorDeCotacoes fonte;
    private final Duration validade;
    private final Clock relogio;
    private final Map<String, PrecoGuardado> guardados = new ConcurrentHashMap<>();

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
            if (guardado != null && aindaVale(guardado, agora)) {
                precos.put(ativo.simbolo(), guardado.preco());
            } else {
                faltando.add(ativo);
            }
        }

        // 2) só o que falta vai para a fonte, e a resposta fica guardada
        if (!faltando.isEmpty()) {
            fonte.precosEmReais(faltando).forEach((simbolo, preco) -> {
                guardados.put(simbolo, new PrecoGuardado(preco, agora));
                precos.put(simbolo, preco);
            });
        }
        return precos;
    }

    private boolean aindaVale(PrecoGuardado guardado, Instant agora) {
        return agora.isBefore(guardado.buscadoEm().plus(validade));
    }
}