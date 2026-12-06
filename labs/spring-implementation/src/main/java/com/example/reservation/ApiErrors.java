package com.example.reservation;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
@RestControllerAdvice
public class ApiErrors{
 @ExceptionHandler(ReservationError.class) public ResponseEntity<Map<String,String>> domain(ReservationError e){return ResponseEntity.status(e.status()).body(Map.of("code",e.getMessage()));}
 @ExceptionHandler(MethodArgumentNotValidException.class) public ResponseEntity<Map<String,String>> validation(){return ResponseEntity.badRequest().body(Map.of("code","INVALID_INPUT"));}
}
