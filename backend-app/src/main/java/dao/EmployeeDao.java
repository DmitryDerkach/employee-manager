package dao;

import model.Employee;

import java.util.List;

/* Описание (2026): доступ к таблице employees (реализация — EmployeeDaoImpl на Hibernate). */
public interface EmployeeDao {
    // Сохранить нового сотрудника
    void save(Employee employee);

    // Найти сотрудника по ID
    Employee findById(Long id);

    // 2026: to report a repeated email as 409 before the unique constraint of the table fails
    Employee findByEmail(String email);

    // Получить список всех сотрудников
    List<Employee> findAll();
}
