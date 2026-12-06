package exception;

/* Описание (2026): контакта или записи журнала с таким id нет -> RestExceptionHandler отвечает 404 Not Found.
 * (Бывший EmployeeNotFoundException: раньше GET /employees/999 отвечал 200 с пустым телом.) */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
