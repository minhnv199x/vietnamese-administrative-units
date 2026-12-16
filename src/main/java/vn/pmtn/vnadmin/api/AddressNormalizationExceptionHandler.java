package vn.pmtn.vnadmin.api;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.pmtn.vnadmin.normalization.service.InvalidWardCodeException;

/** Error body of the normalize endpoint: {@code {status, error, message, fieldErrors}}. Other APIs are untouched. */
@RestControllerAdvice(assignableTypes = AddressNormalizationController.class)
public class AddressNormalizationExceptionHandler {

    public record ErrorResponse(int status, String error, String message, Map<String, String> fieldErrors) {}

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> invalidRequest(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError e : ex.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(e.getField(), e.getDefaultMessage());
        }
        return badRequest("Dữ liệu đầu vào không hợp lệ", fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> unreadable(HttpMessageNotReadableException ex) {
        return badRequest("Body JSON không hợp lệ", Map.of());
    }

    @ExceptionHandler(InvalidWardCodeException.class)
    public ResponseEntity<ErrorResponse> invalidWard(InvalidWardCodeException ex) {
        return badRequest(ex.getMessage(), Map.of("wardCode", "không tồn tại trong danh mục hiện hành"));
    }

    private static ResponseEntity<ErrorResponse> badRequest(String message, Map<String, String> fieldErrors) {
        HttpStatus status = HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status)
                .body(new ErrorResponse(status.value(), status.getReasonPhrase(), message, fieldErrors));
    }
}
