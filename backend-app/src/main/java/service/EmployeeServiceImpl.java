package service;

import dao.EmployeeDao;
import exception.DuplicateEmailException;
import exception.EmployeeNotFoundException;
import exception.ValidationException;
import model.Employee;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

// @Service — говорит Спрингу: "Это класс бизнес-логики. Создай его бин".
// Это аналог @Repository, только для другого слоя.
@Service
@Transactional // Транзакции лучше управлять на уровне Сервиса!
public class EmployeeServiceImpl implements EmployeeService {

    // 2026: a simple shape check (something@something.something); the browser form checks the same with type="email"
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    // Сервис "нанимает" DAO для грязной работы с базой
    private final EmployeeDao employeeDao;

    // 2026: constructor injection instead of an @Autowired field - the unit test passes its own DAO without Spring
    @Autowired
    public EmployeeServiceImpl(EmployeeDao employeeDao) {
        this.employeeDao = employeeDao;
    }

    @Override
    public Employee registerEmployee(Employee employee) {
        // Здесь могла бы быть проверка:
        // if (employee.getSalary() < 0) throw new RuntimeException("Рабский труд запрещен!");
        // fix 2026: the check is here now. Without it a missing email or name failed in the database
        // (not-null constraint) and a repeated email on the unique constraint - both as HTTP 500;
        // a negative salary was saved.
        validate(employee);
        if (employeeDao.findByEmail(employee.getEmail()) != null) {
            throw new DuplicateEmailException(employee.getEmail());
        }

        // Если всё ок — поручаем DAO сохранить
        employeeDao.save(employee);
        return employee;
    }

    @Override
    public Employee getEmployeeById(Long id) {
        // fix 2026: an unknown id returned null -> HTTP 200 with an empty body; now 404
        Employee employee = employeeDao.findById(id);
        if (employee == null) {
            throw new EmployeeNotFoundException(id);
        }
        return employee;
    }

    @Override
    public List<Employee> getAllEmployees() {
        return employeeDao.findAll();
    }

    // 2026: the same rules as the columns of the table (first_name, last_name, email NOT NULL) plus a sane email
    // and a salary that is not negative
    private void validate(Employee employee) {
        if (employee == null) {
            throw new ValidationException("Employee is required");
        }
        if (isBlank(employee.getFirstName())) {
            throw new ValidationException("firstName is required");
        }
        if (isBlank(employee.getLastName())) {
            throw new ValidationException("lastName is required");
        }
        if (isBlank(employee.getEmail())) {
            throw new ValidationException("email is required");
        }
        if (!EMAIL.matcher(employee.getEmail()).matches()) {
            throw new ValidationException("email is not valid: " + employee.getEmail());
        }
        if (employee.getSalary() != null && employee.getSalary() < 0) {
            throw new ValidationException("salary must not be negative");
        }
        if (employee.getId() != null) {
            throw new ValidationException("id is assigned by the database, do not send it");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
