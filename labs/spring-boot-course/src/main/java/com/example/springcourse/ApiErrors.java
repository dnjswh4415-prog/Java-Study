package com.example.springcourse;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
@RestControllerAdvice
class ApiErrors {
    record ErrorBody(String code){}
    @ExceptionHandler({MethodArgumentNotValidException.class,IllegalArgumentException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST) ErrorBody invalid(){return new ErrorBody("INVALID_INPUT");}
    @ExceptionHandler(ItemMissing.class)
    @ResponseStatus(HttpStatus.NOT_FOUND) ErrorBody missing(){return new ErrorBody("ITEM_MISSING");}
    @ExceptionHandler({StockConflict.class,ObjectOptimisticLockingFailureException.class})
    @ResponseStatus(HttpStatus.CONFLICT) ErrorBody conflict(){return new ErrorBody("STOCK_CONFLICT");}
}
