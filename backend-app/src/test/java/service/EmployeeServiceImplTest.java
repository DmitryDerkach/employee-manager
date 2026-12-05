package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dao.EmployeeDao;
import exception.DuplicateEmailException;
import exception.EmployeeNotFoundException;
import exception.ValidationException;
import model.Employee;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

/* Описание (2026): модульные тесты бизнес-правил EmployeeServiceImpl — без Spring, Tomcat и базы:
 * вместо Hibernate DAO подставляется простой список в памяти. Эти правила раньше не проверялись нигде,
 * а их отсутствие давало 500 на неверных данных. */
class EmployeeServiceImplTest {

    // an EmployeeDao that keeps the employees in a list and gives ids like the database would
    private static final class InMemoryDao implements EmployeeDao {
        private final List<Employee> rows = new ArrayList<>();
        private long nextId = 1;

        @Override
        public void save(Employee employee) {
            employee.setId(nextId++);
            rows.add(employee);
        }

        @Override
        public Employee findById(Long id) {
            return rows.stream().filter(e -> e.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public Employee findByEmail(String email) {
            return rows.stream().filter(e -> e.getEmail().equals(email)).findFirst().orElse(null);
        }

        @Override
        public List<Employee> findAll() {
            return new ArrayList<>(rows);
        }
    }

    private InMemoryDao dao;
    private EmployeeService service;

    @BeforeEach
    void setUp() {
        dao = new InMemoryDao();
        service = new EmployeeServiceImpl(dao);
    }

    private static Employee valid(String email) {
        return new Employee("Ivan", "Ivanov", email, "IT", 1000.0);
    }

    @Test
    void registersAValidEmployee() {
        Employee saved = service.registerEmployee(valid("ivan@example.com"));
        assertNotNull(saved.getId());
        assertEquals(1, service.getAllEmployees().size());
        assertEquals("ivan@example.com", service.getEmployeeById(saved.getId()).getEmail());
    }

    @Test
    void salaryAndDepartmentAreOptional() {
        Employee saved = service.registerEmployee(new Employee("Ivan", "Ivanov", "ivan@example.com", null, null));
        assertNotNull(saved.getId());
    }

    @Test
    void zeroSalaryIsAllowed() {
        Employee employee = valid("zero@example.com");
        employee.setSalary(0.0);
        assertNotNull(service.registerEmployee(employee).getId());
    }

    @Test
    void negativeSalaryIsRejected() {
        Employee employee = valid("neg@example.com");
        employee.setSalary(-5.0);
        ValidationException e = assertThrows(ValidationException.class, () -> service.registerEmployee(employee));
        assertEquals("salary must not be negative", e.getMessage());
        assertTrue(dao.findAll().isEmpty());
    }

    @Test
    void missingFieldsAreRejected() {
        assertEquals("email is required", assertThrows(ValidationException.class,
                () -> service.registerEmployee(new Employee("Ivan", "Ivanov", null, "IT", 1.0))).getMessage());
        assertEquals("firstName is required", assertThrows(ValidationException.class,
                () -> service.registerEmployee(new Employee(" ", "Ivanov", "a@b.c", "IT", 1.0))).getMessage());
        assertEquals("lastName is required", assertThrows(ValidationException.class,
                () -> service.registerEmployee(new Employee("Ivan", null, "a@b.c", "IT", 1.0))).getMessage());
        assertThrows(ValidationException.class, () -> service.registerEmployee(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"plain", "no-at.example.com", "two@@example.com", "a@b", "with space@example.com"})
    void invalidEmailIsRejected(String email) {
        assertThrows(ValidationException.class, () -> service.registerEmployee(valid(email)));
    }

    @Test
    void anIdFromTheClientIsRejected() {
        Employee employee = valid("id@example.com");
        employee.setId(42L);
        assertThrows(ValidationException.class, () -> service.registerEmployee(employee));
    }

    @Test
    void repeatedEmailIsAConflict() {
        service.registerEmployee(valid("dup@example.com"));
        assertThrows(DuplicateEmailException.class, () -> service.registerEmployee(valid("dup@example.com")));
        assertEquals(1, dao.findAll().size());
    }

    @Test
    void unknownIdIsNotFound() {
        EmployeeNotFoundException e = assertThrows(EmployeeNotFoundException.class, () -> service.getEmployeeById(999L));
        assertEquals("Employee with id 999 not found", e.getMessage());
    }
}
