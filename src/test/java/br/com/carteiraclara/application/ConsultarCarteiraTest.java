package br.com.carteiraclara.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.carteiraclara.domain.Ativo;
import br.com.carteiraclara.domain.Cotacao;
import br.com.carteiraclara.domain.Dinheiro;
import br.com.carteiraclara.domain.Posicao;
import br.com.carteiraclara.domain.PosicaoRepositorio;
import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/** Testa a consulta da carteira com dublês das duas portas (sem banco e sem internet). */
@ExtendWith(MockitoExtension.class)
class ConsultarCarteiraTest {

    // custo 0,5 x 300.000 = 150.000,00
    private static final Posicao BTC = Posicao.de(Ativo.BITCOIN, "0.5", "300000");
    // custo 2 x 15.000 = 30.000,00
    private static final Posicao ETH = Posicao.de(Ativo.ETHEREUM, "2", "15000");

    @Mock
    private PosicaoRepositorio posicoes;

    @Mock
    private ProvedorDeCotacoes cotacoes;

    private ConsultarCarteira consultar;

    @BeforeEach
    void preparar() {
        consultar = new ConsultarCarteira(posicoes, cotacoes);
    }

    @Test
    void calculaTudoQuandoTodosOsPrecosVieram() {
        when(posicoes.listarTodas()).thenReturn(List.of(BTC, ETH));
        when(cotacoes.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM))).thenReturn(Map.of(
                "BTC", cotacao(Ativo.BITCOIN, "350000"),
                "ETH", cotacao(Ativo.ETHEREUM, "18000")));

        var resumo = consultar.executar();

        assertThat(resumo.itens()).hasSize(2);
        assertThat(resumo.itens().get(0).mercado()).contains(mercado("175000", "25000", "16.67"));
        assertThat(resumo.itens().get(1).mercado()).contains(mercado("36000", "6000", "20.00"));
        assertThat(resumo.custoTotal()).isEqualTo(Dinheiro.de("180000"));
        assertThat(resumo.mercado()).contains(mercado("211000", "31000", "17.22"));
        assertThat(resumo.ativosSemPreco()).isEmpty();
    }

    @Test
    void ativoSemPrecoFicaSemValoresDeMercadoEForaDoTotal() {
        when(posicoes.listarTodas()).thenReturn(List.of(BTC, ETH));
        when(cotacoes.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM)))
                .thenReturn(Map.of("BTC", cotacao(Ativo.BITCOIN, "350000")));

        var resumo = consultar.executar();

        var itemEth = resumo.itens().get(1);
        assertThat(itemEth.custo()).isEqualTo(Dinheiro.de("30000"));
        assertThat(itemEth.mercado()).isEmpty();
        // o custo total conta tudo; o mercado do total só conta o BTC
        assertThat(resumo.custoTotal()).isEqualTo(Dinheiro.de("180000"));
        assertThat(resumo.mercado()).contains(mercado("175000", "25000", "16.67"));
        assertThat(resumo.ativosSemPreco()).containsExactly("ETH");
    }

    @Test
    void seACoinGeckoFalharNinguemTemPrecoEOTotalFicaSemMercado() {
        when(posicoes.listarTodas()).thenReturn(List.of(BTC, ETH));
        // o provedor devolve vazio quando a CoinGecko está fora do ar ou no limite
        when(cotacoes.cotacoesEmReais(Set.of(Ativo.BITCOIN, Ativo.ETHEREUM))).thenReturn(Map.of());

        var resumo = consultar.executar();

        assertThat(resumo.custoTotal()).isEqualTo(Dinheiro.de("180000"));
        assertThat(resumo.mercado()).isEmpty();
        assertThat(resumo.ativosSemPreco()).containsExactly("BTC", "ETH");
    }

    @Test
    void pedePrecoSoDosAtivosQueEstaoNaCarteira() {
        when(posicoes.listarTodas()).thenReturn(List.of(BTC));
        when(cotacoes.cotacoesEmReais(Set.of(Ativo.BITCOIN)))
                .thenReturn(Map.of("BTC", cotacao(Ativo.BITCOIN, "350000")));

        var resumo = consultar.executar();

        assertThat(resumo.ativosSemPreco()).isEmpty();
        assertThat(resumo.mercado()).contains(mercado("175000", "25000", "16.67"));
    }

    @Test
    void carteiraVaziaNemChamaACoinGecko() {
        when(posicoes.listarTodas()).thenReturn(List.of());

        var resumo = consultar.executar();

        assertThat(resumo.itens()).isEmpty();
        assertThat(resumo.custoTotal()).isEqualTo(Dinheiro.zero());
        assertThat(resumo.mercado()).isEmpty();
        assertThat(resumo.ativosSemPreco()).isEmpty();
        verifyNoInteractions(cotacoes);
    }

    @Test
    void carteiraSoComMoedaGanhadaTemLucroMasNaoTemVariacao() {
        var ganhada = Posicao.de(Ativo.ETHEREUM, "1", "0");
        when(posicoes.listarTodas()).thenReturn(List.of(ganhada));
        when(cotacoes.cotacoesEmReais(Set.of(Ativo.ETHEREUM)))
                .thenReturn(Map.of("ETH", cotacao(Ativo.ETHEREUM, "12000")));

        var total = consultar.executar().mercado().orElseThrow();

        assertThat(total.lucroOuPrejuizo()).isEqualTo(Dinheiro.de("12000"));
        assertThat(total.variacaoPercentual()).isEmpty();
    }

    /** A hora não entra nas contas da carteira: aqui serve qualquer uma. */
    private static Cotacao cotacao(Ativo ativo, String preco) {
        return new Cotacao(ativo, new BigDecimal(preco), Instant.parse("2026-12-17T20:00:00Z"));
    }

    private static ValorDeMercado mercado(String valorAtual, String lucro, String variacao) {
        return new ValorDeMercado(Dinheiro.de(valorAtual), Dinheiro.de(lucro), Optional.of(new BigDecimal(variacao)));
    }
}