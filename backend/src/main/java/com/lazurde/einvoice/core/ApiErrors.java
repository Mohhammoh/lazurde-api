package com.lazurde.einvoice.core;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.security.access.AccessDeniedException;

@RestControllerAdvice @Profile("core")
public class ApiErrors {
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> conflict(){return error(HttpStatus.CONFLICT,"Duplicate code or invalid related resource");}
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> invalid(){return error(HttpStatus.BAD_REQUEST,"Request fields failed validation");}
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> denied(){return error(HttpStatus.FORBIDDEN,"Access denied");}
    private ResponseEntity<ProblemDetail> error(HttpStatus status,String detail){return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status,detail));}
}
