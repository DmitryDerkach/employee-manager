package exception;

/* Описание (2026): данные сотрудника не прошли проверку (нет имени, неверный email, отрицательная зарплата)
 * -> RestExceptionHandler отвечает 400 Bad Request. Раньше такие запросы падали в базе с 500. */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}
