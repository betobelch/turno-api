package io.github.betobelch.turno.comum;

import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.DatabindException;

/** Todo erro sai como ProblemDetail (RFC 9457), com o código do contrato e texto em português. */
@RestControllerAdvice
public class TratadorDeErros extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorDeErros.class);

    public static ProblemDetail problema(CodigoErro codigo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(codigo.status(), detalhe);
        problema.setTitle(codigo.mensagem());
        problema.setProperty("code", codigo.codigo());
        return problema;
    }

    @ExceptionHandler(ErroApi.class)
    ResponseEntity<ProblemDetail> recusa(ErroApi erro) {
        ProblemDetail problema = problema(erro.codigo(), erro.getMessage());
        erro.extras().forEach(problema::setProperty);
        return resposta(problema);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> semPermissao(AccessDeniedException erro) {
        return resposta(problema(CodigoErro.PROIBIDO, CodigoErro.PROIBIDO.mensagem()));
    }

    /** O @Version pegou uma gravação simultânea que passou pela conferência de versão. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> gravacaoSimultanea(ObjectOptimisticLockingFailureException erro) {
        return resposta(problema(
                CodigoErro.CONFLITO_DE_VERSAO, "Outra pessoa gravou ao mesmo tempo. Nada foi alterado: recarregue."));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ProblemDetail> parametroInvalido(ConstraintViolationException erro) {
        return resposta(invalido(erro.getConstraintViolations().stream()
                .map(v -> new ErroApi.Campo(v.getPropertyPath().toString(), v.getMessage()))
                .toList()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> inesperado(Exception erro) {
        LOG.error("Erro inesperado", erro);
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "Algo deu errado aqui. Tente de novo em instantes.");
        problema.setTitle("Erro interno.");
        problema.setProperty("code", "internal");
        return resposta(problema);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException erro, HttpHeaders headers, HttpStatusCode status, WebRequest pedido) {
        List<ErroApi.Campo> campos = erro.getBindingResult().getAllErrors().stream()
                .map(e -> new ErroApi.Campo(
                        e instanceof FieldError campo ? campo.getField() : e.getObjectName(), e.getDefaultMessage()))
                .toList();
        return ResponseEntity.unprocessableContent().body(invalido(campos));
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException erro, HttpHeaders headers, HttpStatusCode status, WebRequest pedido) {
        List<ErroApi.Campo> campos = erro.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(e -> new ErroApi.Campo(
                                e instanceof FieldError campo
                                        ? campo.getField()
                                        : r.getMethodParameter().getParameterName(),
                                e.getDefaultMessage())))
                .toList();
        return ResponseEntity.unprocessableContent().body(invalido(campos));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException erro, HttpHeaders headers, HttpStatusCode status, WebRequest pedido) {
        String caminho = erro.getCause() instanceof DatabindException causa
                ? causa.getPath().stream()
                        .map(p -> p.getPropertyName() == null ? "[" + p.getIndex() + "]" : p.getPropertyName())
                        .reduce("", (a, b) -> a.isEmpty() || b.startsWith("[") ? a + b : a + "." + b)
                : "";
        ProblemDetail problema = problema(CodigoErro.INVALIDO, "Não foi possível ler o corpo do pedido.");
        problema.setStatus(HttpStatus.BAD_REQUEST);
        if (!caminho.isEmpty()) {
            problema.setProperty(
                    "errors", List.of(new ErroApi.Campo(caminho, "campo desconhecido ou em formato inválido")));
        }
        return ResponseEntity.badRequest().body(problema);
    }

    /** Os demais erros do Spring MVC (rota, método, parâmetro) ganham o código do contrato. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception erro, Object corpo, HttpHeaders headers, HttpStatusCode status, WebRequest pedido) {
        CodigoErro codigo = Map.of(404, CodigoErro.NAO_ENCONTRADO).getOrDefault(status.value(), CodigoErro.INVALIDO);
        ProblemDetail problema = problema(codigo, codigo.mensagem());
        problema.setStatus(status.value());
        return new ResponseEntity<>(problema, headers, status);
    }

    private static ProblemDetail invalido(List<ErroApi.Campo> campos) {
        ProblemDetail problema = problema(CodigoErro.INVALIDO, "Corrija os campos indicados.");
        problema.setProperty("errors", campos);
        return problema;
    }

    private static ResponseEntity<ProblemDetail> resposta(ProblemDetail problema) {
        return ResponseEntity.status(problema.getStatus()).body(problema);
    }
}
