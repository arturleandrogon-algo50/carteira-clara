package br.com.carteiraclara.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carteiraclara.application.ConsultarCarteira;
import br.com.carteiraclara.application.RegistrarPosicao;
import jakarta.validation.Valid;

/**
 * Endereços HTTP das posições. Só traduz HTTP/JSON para os casos de uso:
 * as regras ficam no domínio e na application.
 */
@RestController
@RequestMapping("/api/posicoes")
public class PosicaoController {

    private final RegistrarPosicao registrarPosicao;
    private final ConsultarCarteira consultarCarteira;

    public PosicaoController(RegistrarPosicao registrarPosicao, ConsultarCarteira consultarCarteira) {
        this.registrarPosicao = registrarPosicao;
        this.consultarCarteira = consultarCarteira;
    }

    /** POST /api/posicoes — registra (ou substitui) a posição de um ativo. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PosicaoResponse registrar(@Valid @RequestBody RegistrarPosicaoRequest pedido) {
        var posicao = registrarPosicao.executar(pedido.simbolo(), pedido.quantidade(), pedido.precoMedio());
        return PosicaoResponse.de(posicao);
    }

    /** GET /api/posicoes — resumo da carteira com os preços atuais da CoinGecko. */
    @GetMapping
    public ResumoCarteiraResponse consultar() {
        return ResumoCarteiraResponse.de(consultarCarteira.executar());
    }
}