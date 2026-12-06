package com.example.api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/* Описание (2026): Контакт со стороны тестов (бывший EmployeeDto): тесты не зависят от классов приложения и видят
 * только JSON API (принцип «чёрного ящика»). Даты — строки, как в JSON. */
@Data // Генерирует геттеры, сеттеры, toString, equals
@Builder // Позволяет создавать объекты через .builder().build()
@NoArgsConstructor // Пустой конструктор (нужен для Jackson)
@AllArgsConstructor // Конструктор со всеми полями
@JsonIgnoreProperties(ignoreUnknown = true) // Если сервер вернет лишнее поле, не падать
@JsonInclude(JsonInclude.Include.NON_NULL) // 2026: an unset field is not sent at all (not "email": null)
public class ContactDto {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String organization;
    private String notes;
    private List<String> tags;
    private String lastInteraction;
}
