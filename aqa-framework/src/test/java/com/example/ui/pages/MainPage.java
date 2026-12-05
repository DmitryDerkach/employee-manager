package com.example.ui.pages;

import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.*;

/* Описание (2026): Page Object главной страницы: таблица сотрудников, кнопка «Добавить», меню (виджет
 * MenuWidget). */
public class MainPage {

    // Внедряем (композиция) наше меню
    // Теперь через mainPage.menu().clickAbout() мы можем кликать
    public final MenuWidget menu = new MenuWidget();

    private final SelenideElement header = $("h2");
    private final SelenideElement addButton = $("button.btn-primary");
    private final ElementsCollection employeeRows = $$("tr");
    private final SelenideElement tableBody = $("#employee-table-body");

    public void openPage() {
        open("/index.html"); // Явно указываем index.html
    }

    public void checkHeaderVisible() {
        header.shouldHave(text("Employee Manager"));
    }

    // ... остальные методы (clickAddButton и т.д.) оставь как были
    public void clickAddButton() {
        addButton.shouldBe(visible).click();
    }

    public void checkLastEmployee(String expectedName, String expectedEmail) {
        employeeRows.last().shouldHave(text(expectedName), text(expectedEmail));
    }

    // 2026: for the XSS test - the exact text must be visible in the table
    public void checkTableContains(String expectedText) {
        tableBody.shouldHave(text(expectedText));
    }

    // 2026: no JavaScript alert is open (a script from the data would open one)
    public void checkNoAlert() {
        try {
            com.codeborne.selenide.WebDriverRunner.getWebDriver().switchTo().alert();
            throw new AssertionError("An alert is open: a script from the data was executed");
        } catch (org.openqa.selenium.NoAlertPresentException expected) {
            // fine
        }
    }
}