package br.com.carteiraclara.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;

/**
 * Um preço guardado no histórico: quanto 1 unidade do ativo valia em reais,
 * e em que momento (a hora informada pela fonte, ex.: a CoinGecko).
 *
 * <p>O preço é arredondado para 8 casas, o tamanho da coluna do banco. Aqui
 * isso é aceitável: o preço vem da fonte, não foi digitado pela pessoa.
 * Já um preço grande demais para a coluna é recusado.
 */
public record Cotacao(Ativo ativo, BigDecimal precoEmReais, Instant cotadoEm) {

    private static final int CASAS = 8;

    /** A coluna NUMERIC(28,8) do banco guarda no máximo 20 dígitos antes da vírgula. */
    private static final BigDecimal LIMITE_DO_BANCO = new BigDecimal("1E20");

    public Cotacao {
        Objects.requireNonNull(ativo, "O ativo não pode ser nulo");
        Objects.requireNonNull(precoEmReais, "O preço não pode ser nulo");
        Objects.requireNonNull(cotadoEm, "A hora da cotação não pode ser nula");
        precoEmReais = precoEmReais.setScale(CASAS, RoundingMode.HALF_EVEN);
        if (precoEmReais.signum() <= 0) {
            throw new IllegalArgumentException("O preço da cotação precisa ser maior que zero");
        }
        if (precoEmReais.compareTo(LIMITE_DO_BANCO) >= 0) {
            throw new IllegalArgumentException("O preço da cotação passa do limite de 20 dígitos antes da vírgula");
        }
    }
}