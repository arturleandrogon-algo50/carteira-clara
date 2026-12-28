package br.com.carteiraclara.infra.cotacoes;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.Mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.carteiraclara.domain.Ativo;
import br.com.carteiraclara.domain.Cotacao;
import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/** Testa o cache com uma fonte dublê e um relógio que a gente adianta à mão. */
@ExtendWith(MockitoExtension.class)
class CotacoesEmCacheTest {

    /** A hora que a CoinGecko informou: 10 minutos antes do início do teste. */
    private static final Instant HORA_DA_COTACAO = Instant.parse("2026-12-01T11:50:00Z");

    private static final Cotacao BTC_ANTIGO = cotacao(Ativo.BITCOIN, "350000", HORA_DA_COTACAO);
    private static final Cotacao BTC_NOVO =
            cotacao(Ativo.BITCOIN, "360000", HORA_DA_COTACAO.plusSeconds(300));
    private static final Cotacao ETH = cotacao(Ativo.ETHEREUM, "18000", HORA_DA_COTACAO);

    @Mock
    private ProvedorDeCotacoes fonte;

    private final RelogioDeTeste relogio = new RelogioDeTeste();

    private CotacoesEmCache cache;

    @BeforeEach
    void preparar() {
        cache = new CotacoesEmCache(fonte, Duration.ofSeconds(60), relogio);
    }

    @Test
    void aValidadeContaDesdeABuscaENaoDesdeAHoraDaCotacao() {
        when(fonte.cotacoesEmReais(Set.of(Ativo.BITCOIN))).thenReturn(Map.of("BTC", BTC_ANTIGO));

        cache.cotacoesEmReais(Set.of(Ativo.BITCOIN));
        relogio.avancar(Duration.ofSeconds(59));
        var cotacoes = cache.cotacoesEmReais(Set.of(Ativo.BITCOIN));

        // a cotação já tem quase 11 minutos, mas foi buscada há 59 segundos: ainda vale
        assertThat(cotacoes).isEqualTo(Map.of("BTC", BTC_ANTIGO)); // com a hora da CoinGecko
        verify(fonte, times(1)).cotacoesEmReais(any());
    }

    @Test
    void cotacaoVencidaEBuscadaDeNovo() {
        when(fonte.cotacoesEmReais(Set.of(Ativo.BITCOIN)))
                .thenReturn(Map.of("BTC", BTC_ANTIGO))
                .thenReturn(Map.of("BTC", BTC_NOVO));

        cache.cotacoesEmReais(Set.of(Ativo.BITCOIN));
        relogio.avancar(Duration.ofSeconds(60));
        var cotacoes = cache.cotacoesEmReais(Set.of(Ativo.BITCOIN));

        assertThat(cotacoes).isEqualTo(Map.of("BTC", BTC_NOVO));
        verify(fonte, times(2)).cotacoesEmReais(any());
    }

    @Test
    void soPedeAFonteACotacaoQueNaoEstaGuardada() {
        when(fonte.cotacoesEmReais(Set.of(Ativo.BITCOIN))).thenReturn(Map.of("BTC", BTC_ANTIGO));
        when(fonte.cotacoesEmReais(Set.of(Ativo.ETHEREUM))).thenReturn(Map.of("ETH", ETH));

        cache.cotacoesEmReais(Set.of(Ativo.BITCOIN));
        var cotacoes = cache.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM));

        assertThat(cotacoes).isEqualTo(Map.of("BTC", BTC_ANTIGO, "ETH", ETH));
        verify(fonte).cotacoesEmReais(Set.of(Ativo.ETHEREUM)); // o BTC não foi pedido de novo
    }

    @Test
    void cotacaoVencidaNaoEUsadaEFalhaNaoFicaGuardada() {
        when(fonte.cotacoesEmReais(Set.of(Ativo.BITCOIN)))
                .thenReturn(Map.of("BTC", BTC_ANTIGO))
                .thenReturn(Map.of())                  // depois de vencer, a CoinGecko falhou
                .thenReturn(Map.of("BTC", BTC_NOVO));  // e em seguida voltou

        cache.cotacoesEmReais(Set.of(Ativo.BITCOIN));
        relogio.avancar(Duration.ofSeconds(61));
        var comAFonteForaDoAr = cache.cotacoesEmReais(Set.of(Ativo.BITCOIN));
        var quandoAFonteVoltou = cache.cotacoesEmReais(Set.of(Ativo.BITCOIN));

        assertThat(comAFonteForaDoAr).isEmpty();
        assertThat(quandoAFonteVoltou).isEqualTo(Map.of("BTC", BTC_NOVO));
    }

    @Test
    void cotacaoAtrasadaNaoSobrescreveANova() {
        // C-05: duas consultas ao mesmo tempo.
        // A consulta A pede a cotação e a CoinGecko demora. Enquanto isso,
        // a consulta B pede de novo, recebe uma mais nova e guarda.
        // Só depois chega a resposta atrasada da A, com a cotação antiga.
        when(fonte.cotacoesEmReais(Set.of(Ativo.BITCOIN)))
                .thenAnswer(chamadaDaA -> {
                    relogio.avancar(Duration.ofSeconds(1));
                    cache.cotacoesEmReais(Set.of(Ativo.BITCOIN)); // consulta B, no meio da A
                    return Map.of("BTC", BTC_ANTIGO);             // resposta atrasada da A
                })
                .thenReturn(Map.of("BTC", BTC_NOVO));             // resposta da B

        var respostaDaA = cache.cotacoesEmReais(Set.of(Ativo.BITCOIN)); // consulta A
        var depois = cache.cotacoesEmReais(Set.of(Ativo.BITCOIN));

        assertThat(respostaDaA).isEqualTo(Map.of("BTC", BTC_NOVO));
        assertThat(depois).isEqualTo(Map.of("BTC", BTC_NOVO));
        verify(fonte, times(2)).cotacoesEmReais(any()); // só A e B; a última veio do cache
    }

    private static Cotacao cotacao(Ativo ativo, String preco, Instant hora) {
        return new Cotacao(ativo, new BigDecimal(preco), hora);
    }

    /** Relógio de mentira: começa num instante fixo e só anda quando o teste manda. */
    private static final class RelogioDeTeste extends Clock {

        private Instant agora = Instant.parse("2026-12-01T12:00:00Z");

        void avancar(Duration tempo) {
            agora = agora.plus(tempo);
        }

        @Override
        public Instant instant() {
            return agora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }
    }
}