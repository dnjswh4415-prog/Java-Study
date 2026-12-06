package com.example.commerce;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestControllerAdvice
class CommerceErrors{
 @ExceptionHandler(PessimisticLockingFailureException.class)
 ResponseEntity<Map<String,String>> retryable(PessimisticLockingFailureException e){
  return ResponseEntity.status(503).header("Retry-After","1").body(Map.of("message","잠금 충돌로 요청을 완료하지 못했습니다. 동일 멱등 키로 상태를 확인한 뒤 제한적으로 재시도하세요."));
 }
}
