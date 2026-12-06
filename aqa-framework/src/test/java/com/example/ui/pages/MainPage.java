package com.example.ui.pages;

import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.CollectionCondition.size;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;
import static com.codeborne.selenide.Selenide.open;

/* Описание (2026): Page Object главной страницы: таблица контактов, поиск, фильтр по тегу, кнопка «Добавить»,
 * кнопки строки (изменить, удалить), меню (виджет MenuWidget). */
public class MainPage {

    // Внедряем (композиция) наше меню
    // Теперь через mainPage.menu.clickAbout() мы можем кликать
    public final MenuWidget menu = new MenuWidget();

    private final SelenideElement header = $("h2");
    private final SelenideElement addButton = $("#add-contact");
    private final SelenideElement searchInput = $("#search");
    private final SelenideElement tagFilter = $("#tag-filter");
    private final SelenideElement tableBody = $("#contact-table-body");
    private final ElementsCollection contactRows = $$("#contact-table-body tr[data-id]");

    public void openPage() {
        open("/index.html"); // Явно указываем index.html
    }

    public void checkHeaderVisible() {
        header.shouldHave(text("Контакты"));
    }

    public void clickAddButton() {
        addButton.shouldBe(visible).click();
    }

    // 2026 (CRM): the table reloads 250 ms after the last key - wait for the expected rows, not for a time
    public void search(String query) {
        searchInput.setValue(query);
    }

    public void filterByTag(String tag) {
        tagFilter.selectOptionByValue(tag);
    }

    public SelenideElement row(String name) {
        return contactRows.findBy(text(name));
    }

    public void checkRowCount(int expected) {
        contactRows.shouldHave(size(expected));
    }

    public void checkRow(String name, String... texts) {
        SelenideElement row = row(name).shouldBe(visible);
        for (String expected : texts) {
            row.shouldHave(text(expected));
        }
    }

    public void checkNothingFound() {
        tableBody.shouldHave(text("Ничего не найдено"));
    }

    public void clickEdit(String name) {
        row(name).$(".btn-edit").click();
    }

    // the page asks "Delete ...?" with a browser confirm(); Selenide presses OK
    public void deleteRow(String name) {
        row(name).$(".btn-delete").click();
        Selenide.confirm();
    }

    public void openDetails(String name) {
        row(name).$(".contact-name").click();
    }

    // for the XSS test - the exact text must be visible in the table
    public void checkTableContains(String expectedText) {
        tableBody.shouldHave(text(expectedText));
    }

    // no JavaScript alert is open (a script from the data would open one)
    public void checkNoAlert() {
        try {
            com.codeborne.selenide.WebDriverRunner.getWebDriver().switchTo().alert();
            throw new AssertionError("An alert is open: a script from the data was executed");
        } catch (org.openqa.selenium.NoAlertPresentException expected) {
            // fine
        }
    }
}
