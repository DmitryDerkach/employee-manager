package service; // или com.example.service, если ты вернул пакеты

import model.Employee;

import java.util.List;

/* Описание (2026): бизнес-логика сотрудников (слой между контроллером и DAO). С 2026 года проверяет данные
 * перед сохранением и сообщает об ошибках исключениями из пакета exception. */
public interface EmployeeService {
    // 2026: returns the saved employee (with the id from the database) - POST answers 201 with it
    Employee registerEmployee(Employee employee); // Назвали по-деловому: "Зарегистрировать"

    Employee getEmployeeById(Long id);

    List<Employee> getAllEmployees();
}
