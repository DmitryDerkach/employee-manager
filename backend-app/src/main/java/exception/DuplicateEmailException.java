package exception;

/* Описание (2026): контакт с таким email уже есть -> RestExceptionHandler отвечает 409 Conflict.
 * Раньше повторный email доходил до unique-ограничения в базе и давал 500. */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String email) {
        super("Contact with email " + email + " already exists");
    }
}
