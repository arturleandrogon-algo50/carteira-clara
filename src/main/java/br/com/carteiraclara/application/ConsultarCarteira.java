package br.com.carteiraclara.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import br.com.carteiraclara.domain.Cotacao;
import br.com.carteiraclara.domain.Dinheiro;
import br.com.carteiraclara.domain.Posicao;
import br.com.carteiraclara.domain.PosicaoRepositorio;
import br.com.carteiraclara.domain.ProvedorDeCotacoes;

/**
 * Caso de uso: consultar a carteira com os preços atuais.
 *
 * <p>Os preços vêm da porta {@link ProvedorDeCotacoes} (hoje, a CoinGecko).
 * Ativo sem preço (a fonte não respondeu ou não conhece o ativo) continua na
 * lista com o custo, mas sem valores de mercado, e fica fora do mercado do
 * total (veja {@link ResumoCarteira}).
 */
@Service
public class ConsultarCarteira {

    private static final BigDecimal CEM = new BigDecimal("100");

    private final PosicaoRepositorio posicoes;
    private final ProvedorDeCotacoes cotacoes;

    public ConsultarCarteira(PosicaoRepositorio posicoes, ProvedorDeCotacoes cotacoes) {
        this.posicoes = posicoes;
        this.cotacoes = cotacoes;
    }

    public ResumoCarteira executar() {
        var todas = posicoes.listarTodas();
        var cotacoesAtuais = buscarCotacoes(todas);

        var itens = new ArrayList<ItemCarteira>();
        var ativosSemPreco = new ArrayList<String>();
        var custoTotal = Dinheiro.zero();
        var custoComPreco = Dinheiro.zero();
        var valorComPreco = Dinheiro.zero();
        var algumComPreco = false;

        for (var posicao : todas) {
            var simbolo = posicao.ativo().simbolo();
            var custo = posicao.custoTotal();
            custoTotal = custoTotal.somar(custo);

            var cotacao = cotacoesAtuais.get(simbolo);
            if (cotacao == null) {
                ativosSemPreco.add(simbolo);
                itens.add(new ItemCarteira(posicao, custo, Optional.empty()));
                continue;
            }

            var preco = cotacao.precoEmReais();
            var mercado = new ValorDeMercado(
                    posicao.valorAtual(preco),
                    posicao.lucroOuPrejuizo(preco),
                    posicao.variacaoPercentual(preco));
            itens.add(new ItemCarteira(posicao, custo, Optional.of(mercado)));

            custoComPreco = custoComPreco.somar(custo);
            valorComPreco = valorComPreco.somar(mercado.valorAtual());
            algumComPreco = true;
        }

        Optional<ValorDeMercado> mercadoTotal = algumComPreco
                ? Optional.of(totalDeMercado(custoComPreco, valorComPreco))
                : Optional.empty();

        return new ResumoCarteira(itens, custoTotal, mercadoTotal, ativosSemPreco);
    }

    /** Pergunta as cotações só dos ativos da carteira. Carteira vazia não gasta chamada. */
    private Map<String, Cotacao> buscarCotacoes(List<Posicao> todas) {
        if (todas.isEmpty()) {
            return Map.of();
        }
        var ativos = todas.stream().map(Posicao::ativo).collect(Collectors.toSet());
        return cotacoes.cotacoesEmReais(ativos);
    }

    /** Mesma regra da Posicao: variação com 2 casas, vazia se o custo for zero. */
    private static ValorDeMercado totalDeMercado(Dinheiro custo, Dinheiro valorAtual) {
        var lucro = valorAtual.subtrair(custo);
        Optional<BigDecimal> variacao = custo.valor().signum() == 0
                ? Optional.empty()
                : Optional.of(lucro.valor().multiply(CEM).divide(custo.valor(), 2, RoundingMode.HALF_EVEN));
        return new ValorDeMercado(valorAtual, lucro, variacao);
    }
}