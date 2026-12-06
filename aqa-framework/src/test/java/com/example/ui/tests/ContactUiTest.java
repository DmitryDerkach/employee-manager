package com.example.ui.tests;

import com.codeborne.selenide.Configuration;
import com.example.ui.pages.AboutPage;
import com.example.ui.pages.ContactDetailsModal;
import com.example.ui.pages.ContactModal;
import com.example.ui.pages.MainPage;
import config.TestConfig;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/* Описание (2026): UI-тесты (Selenide, Chrome; бывший EmployeeUiTest): открытие страницы, создание контакта через
 * форму, поиск, изменение, удаление, журнал в карточке, ошибка сервера в форме, навигация по меню и защита от XSS. */
public class ContactUiTest {

    // Объявляем наши страницы
    private final MainPage mainPage = new MainPage();
    private final ContactModal modal = new ContactModal();
    private final ContactDetailsModal details = new ContactDetailsModal();
    private final AboutPage aboutPage = new AboutPage();

    @BeforeClass
    public void setUp() {
        Configuration.baseUrl = TestConfig.BASE_URL;
        Configuration.browser = "chrome";
        Configuration.timeout = 5000;
    }

    // a name no other test (and no earlier run) has - the tests share one database
    private static String unique(String prefix) {
        return prefix + System.nanoTime();
    }

    // the data for a test comes through the API (faster and not the subject of the test)
    private static void createViaApi(String json) {
        RestAssured.given()
                .baseUri(TestConfig.BASE_URL)
                .contentType(ContentType.JSON)
                .body(json)
                .when().post("/contacts")
                .then().statusCode(201);
    }

    // fix 2026: stored XSS. A contact whose name is HTML must be shown as text, not executed.
    // In 2026 the first audit run of these tests failed with "UnhandledAlertException: {Alert text : 1}":
    // a record named <img src=x onerror=alert(1)> was in the database and the page ran the script.
    @Test
    public void testHtmlInANameIsShownAsText() {
        String name = "<img src=x onerror=alert('xss')>";
        String marker = unique("Xss");
        createViaApi("{\"firstName\": \"" + name + "\", \"lastName\": \"" + marker + "\","
                + " \"organization\": \"<b>bold</b>\", \"tags\": [\"<script>alert(2)</script>\"]}");

        mainPage.openPage();
        mainPage.search(marker);
        // if the page executed the script, Selenide fails here with UnhandledAlertException
        mainPage.checkTableContains(name);
        mainPage.checkTableContains("<b>bold</b>");
        mainPage.checkNoAlert();
    }

    @Test
    public void testApplicationOpens() {
        mainPage.openPage();
        mainPage.checkHeaderVisible();
    }

    @Test
    public void testCanCreateContactViaUi() {
        // Подготовка данных
        String name = unique("PageObjectUser");
        String email = name.toLowerCase() + "@test.com";

        // 1. Открываем страницу
        mainPage.openPage();

        // 2. Жмем кнопку
        mainPage.clickAddButton();

        // 3. Заполняем форму (Смотри, как чисто стало!)
        modal.fillForm(name, "Bot", "+375 29 123-45-67", email, "DevOps Inc", "Work, Friends");
        modal.clickSave();

        // 4. Проверяем результат (2026 CRM: the table is sorted by name - find the row by the search)
        modal.checkIsClosed();
        mainPage.search(name);
        mainPage.checkRowCount(1);
        mainPage.checkRow(name, email, "DevOps Inc", "+375 29 123-45-67", "friends", "work");
    }

    @Test
    public void testSearchFindsByAnyField() {
        String organization = unique("Garage");
        createViaApi("{\"firstName\": \"Anna\", \"organization\": \"" + organization + "\"}");
        createViaApi("{\"firstName\": \"Boris\", \"organization\": \"" + organization + "\"}");

        mainPage.openPage();
        mainPage.search(organization.toLowerCase());
        mainPage.checkRowCount(2);
        mainPage.search(organization + " nobody");
        mainPage.checkNothingFound();
    }

    @Test
    public void testCanEditContact() {
        String name = unique("Editable");
        createViaApi("{\"firstName\": \"" + name + "\", \"phone\": \"+1 555 0100\", \"organization\": \"Old Ltd\"}");

        mainPage.openPage();
        mainPage.search(name);
        mainPage.clickEdit(name);
        modal.checkFilledWith(name, "+1 555 0100");
        modal.setOrganization("New Ltd");
        modal.clickSave();

        modal.checkIsClosed();
        mainPage.checkRow(name, "New Ltd");
    }

    @Test
    public void testCanDeleteContact() {
        String name = unique("Deletable");
        createViaApi("{\"firstName\": \"" + name + "\"}");

        mainPage.openPage();
        mainPage.search(name);
        mainPage.checkRowCount(1);
        mainPage.deleteRow(name);
        mainPage.checkNothingFound();
    }

    @Test
    public void testJournalInTheCard() {
        String name = unique("Journal");
        createViaApi("{\"firstName\": \"" + name + "\", \"notes\": \"Met at the conference\"}");

        mainPage.openPage();
        mainPage.search(name);
        mainPage.checkRow(name, "—"); // no journal yet
        mainPage.openDetails(name);
        details.checkOpenedFor(name, "Met at the conference");
        details.checkEntries(0);

        details.addEntry("CALL", "Discussed the plans");
        details.checkEntries(1);
        details.checkLatestEntry("Звонок", "Discussed the plans");
        mainPage.checkRow(name, "сегодня"); // the table shows the last contact
    }

    @Test
    public void testServerErrorIsShownInTheForm() {
        String email = unique("taken") + "@test.com";
        createViaApi("{\"firstName\": \"First\", \"email\": \"" + email + "\"}");

        mainPage.openPage();
        mainPage.clickAddButton();
        modal.fillForm("Second", "", "", email, "", "");
        modal.clickSave();
        // 409 from the server: the form stays open and explains why
        modal.checkError("already exists");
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
