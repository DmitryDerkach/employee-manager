package com.example.ui.tests;

import com.codeborne.selenide.Configuration;
import com.example.ui.pages.AboutPage;
import com.example.ui.pages.EmployeeModal;
import com.example.ui.pages.MainPage;
import config.TestConfig;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/* Описание (2026): UI-тесты (Selenide, Chrome): открытие страницы, создание сотрудника через форму, навигация
 * по меню и — с 2026 года — защита от XSS. */
public class EmployeeUiTest {

    // Объявляем наши страницы
    private MainPage mainPage = new MainPage();
    private EmployeeModal modal = new EmployeeModal();
    private AboutPage aboutPage = new AboutPage();

    @BeforeClass
    public void setUp() {
        Configuration.baseUrl = TestConfig.BASE_URL;
        Configuration.browser = "chrome";
        Configuration.timeout = 5000;
    }

    // fix 2026: stored XSS. An employee whose name is HTML must be shown as text, not executed.
    // In 2026 the first audit run of these tests failed with "UnhandledAlertException: {Alert text : 1}":
    // an employee named <img src=x onerror=alert(1)> was in the database and the page ran the script.
    @Test
    public void testHtmlInANameIsShownAsText() {
        String name = "<img src=x onerror=alert('xss')>";
        String email = "xss_" + System.nanoTime() + "@test.com";
        io.restassured.RestAssured.given()
                .baseUri(TestConfig.BASE_URL)
                .contentType(io.restassured.http.ContentType.JSON)
                .body("{\"firstName\": \"" + name + "\", \"lastName\": \"Xss\","
                        + " \"email\": \"" + email + "\", \"department\": \"QA\", \"salary\": 1}")
                .when().post("/employees")
                .then().statusCode(201);

        mainPage.openPage();
        // if the page executed the script, Selenide fails here with UnhandledAlertException
        mainPage.checkTableContains(name);
        mainPage.checkNoAlert();
    }

    @Test
    public void testApplicationOpens() {
        mainPage.openPage();
        mainPage.checkHeaderVisible();
    }

    @Test
    public void testCanCreateEmployeeViaUi() {
        // Подготовка данных
        long timestamp = System.currentTimeMillis();
        String name = "PageObjectUser";
        String email = "po_" + timestamp + "@test.com";

        // 1. Открываем страницу
        mainPage.openPage();

        // 2. Жмем кнопку
        mainPage.clickAddButton();

        // 3. Заполняем форму (Смотри, как чисто стало!)
        modal.fillForm(name, "Bot", email, "DevOps", "5000");
        modal.clickSave();

        // 4. Проверяем результат
        modal.checkIsClosed();
        mainPage.checkLastEmployee(name, email);
    }

    @Test
    public void testNavigationMenu() {
        // 1. Открываем главную
        mainPage.openPage();
        mainPage.checkHeaderVisible();

        // 2. Используем ВИДЖЕТ для перехода на "О проекте"
        mainPage.menu.clickAbout();

        // 3. Проверяем, что мы на странице "О проекте"
        aboutPage.checkHeader();

        // 4. Используем ВИДЖЕТ (уже со страницы About), чтобы вернуться
        aboutPage.menu.clickHome();

        // 5. Проверяем, что вернулись
        mainPage.checkHeaderVisible();
    }
}