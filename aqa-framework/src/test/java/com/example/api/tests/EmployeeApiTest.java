package com.example.api.tests;

import com.example.api.model.EmployeeDto;
import config.TestConfig;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.List;

import static io.restassured.RestAssured.given;

/* Описание (2026): API-тесты (TestNG + REST Assured) на запущенном приложении: создание, чтение и — с 2026
 * года — коды ошибок 400 / 404 / 409. */
public class EmployeeApiTest {

    @BeforeClass
    public void setUp() {
        // Настраиваем RestAssured: говорим ему, где живет наш сервер
        //RestAssured.baseURI = "http://localhost:8080";
        RestAssured.baseURI = TestConfig.BASE_URL;
    }

    @Test
    public void testCanCreateEmployee() {
        // --- 1. Подготовка данных (Arrange) ---
        // Генерируем уникальный email, чтобы при повторном запуске тест не падал из-за дубликата
        String uniqueEmail = "test_" + System.currentTimeMillis() + "@example.com";

        EmployeeDto newEmployee = EmployeeDto.builder()
                .firstName("Auto")
                .lastName("Tester")
                .department("QA")
                .salary(1500.0)
                .email(uniqueEmail)
                .build();

        // --- 2. Действие (Act) - Отправляем POST ---
        given() // "Дано":
                .contentType(ContentType.JSON) // Я отправляю JSON
                .body(newEmployee)             // Вот тело запроса (Jackson сам превратит объект в JSON-строку)
                .when() // "Когда":
                .post("/employees")            // Делаю POST на этот путь
                .then() // "Тогда":
                // fix 2026: the API answers 201 Created with the saved employee (it was 200 with an empty body)
                .statusCode(201)
                .header("Location", org.hamcrest.Matchers.startsWith("/employees/"))
                .body("id", org.hamcrest.Matchers.notNullValue())
                .body("email", org.hamcrest.Matchers.equalTo(uniqueEmail));

        // --- 3. Проверка (Assert) - Проверяем через GET ---
        // Так как POST не вернул нам созданный объект, мы запрашиваем список всех
        List<EmployeeDto> employees = given()
                .when()
                .get("/employees")
                .then()
                .statusCode(200)
                .extract().body()
                // Магия RestAssured + Jackson: преврати JSON-ответ в список объектов EmployeeDto
                .jsonPath().getList(".", EmployeeDto.class);

        // Ищем нашего сотрудника в списке по email
        boolean isFound = employees.stream()
                .anyMatch(e -> e.getEmail().equals(uniqueEmail));

        Assert.assertTrue(isFound, "Сотрудник с email " + uniqueEmail + " не был найден в списке!");
    }

    @Test
    public void testCannotCreateEmployeeWithoutEmail() {
        // --- 1. Prepare (Генерируем сотрудника БЕЗ почты) ---
        EmployeeDto invalidEmployee = EmployeeDto.builder()
                .firstName("Buggy")
                .lastName("Bugov")
                .salary(1000.0)
                .department("QA")
                // .email(...) // СПЕЦИАЛЬНО НЕ ЗАПОЛНЯЕМ EMAIL
                .build();

        // --- 2. Act & Assert (Отправляем и ждем ошибку) ---
        given()
                .contentType(ContentType.JSON)
                .body(invalidEmployee)
                .when()
                .post("/employees")
                .then()
                .log().all() // Эта команда выведет ответ сервера в консоль (чтобы мы увидели ошибку)
                // fix 2026: expected 500 (Internal Server Error) - the test pinned a bug: the request failed deep
                // in the database. A missing field is the client's mistake -> 400 with an explanation.
                .statusCode(400)
                .body("message", org.hamcrest.Matchers.equalTo("email is required"));
    }

    // ---------------------------------------------------------------- 2026: more negative and edge cases

    private static String uniqueEmail(String prefix) {
        return prefix + "_" + System.nanoTime() + "@example.com";
    }

    private static EmployeeDto employee(String email) {
        return EmployeeDto.builder().firstName("Auto").lastName("Tester").department("QA").salary(1500.0)
                .email(email).build();
    }

    @Test
    public void testCanGetEmployeeById() {
        String email = uniqueEmail("by_id");
        Integer id = given().contentType(ContentType.JSON).body(employee(email))
                .when().post("/employees")
                .then().statusCode(201)
                .extract().path("id");

        EmployeeDto found = given().when().get("/employees/" + id)
                .then().statusCode(200)
                .extract().as(EmployeeDto.class);
        Assert.assertEquals(found.getEmail(), email);
        Assert.assertEquals(found.getId(), Long.valueOf(id));
    }

    @Test
    public void testUnknownIdIsNotFound() {
        // was 200 with an empty body
        given().when().get("/employees/999999999")
                .then().statusCode(404)
                .body("status", org.hamcrest.Matchers.equalTo(404))
                .body("message", org.hamcrest.Matchers.equalTo("Employee with id 999999999 not found"));
    }

    @Test
    public void testRepeatedEmailIsAConflict() {
        // was 500 from the unique constraint of the table
        String email = uniqueEmail("dup");
        given().contentType(ContentType.JSON).body(employee(email)).when().post("/employees")
                .then().statusCode(201);
        given().contentType(ContentType.JSON).body(employee(email)).when().post("/employees")
                .then().statusCode(409)
                .body("message", org.hamcrest.Matchers.containsString(email));
    }

    @Test
    public void testNegativeSalaryIsRejected() {
        // was saved
        EmployeeDto negative = employee(uniqueEmail("neg"));
        negative.setSalary(-100.0);
        given().contentType(ContentType.JSON).body(negative).when().post("/employees")
                .then().statusCode(400)
                .body("message", org.hamcrest.Matchers.equalTo("salary must not be negative"));
    }

    @Test
    public void testInvalidEmailIsRejected() {
        given().contentType(ContentType.JSON).body(employee("not-an-email")).when().post("/employees")
                .then().statusCode(400)
                .body("message", org.hamcrest.Matchers.startsWith("email is not valid"));
    }

    @Test
    public void testBrokenJsonIsABadRequest() {
        given().contentType(ContentType.JSON).body("{\"firstName\": \"A\", \"salary\": \"abc\"}")
                .when().post("/employees")
                .then().statusCode(400);
    }
}