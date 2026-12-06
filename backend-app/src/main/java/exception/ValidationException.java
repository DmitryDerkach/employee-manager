package exception;

/* Описание (2026): данные не прошли проверку (нет имени, неверный email или телефон, слишком длинное поле, запись
 * журнала без типа) -> RestExceptionHandler отвечает 400 Bad Request. Раньше такие запросы падали в базе с 500. */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}
