package exception;

/* Описание (2026): сотрудника с таким id нет -> RestExceptionHandler отвечает 404 Not Found.
 * Раньше GET /employees/999 отвечал 200 с пустым телом. */
public class EmployeeNotFoundException extends RuntimeException {

    public EmployeeNotFoundException(Long id) {
        super("Employee with id " + id + " not found");
    }
}
