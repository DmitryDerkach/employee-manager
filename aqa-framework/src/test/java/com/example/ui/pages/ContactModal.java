package com.example.ui.pages;

import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Condition.attribute;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.value;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

/* Описание (2026): Page Object модального окна «Новый контакт» / «Изменить» (бывший EmployeeModal): заполнить
 * форму, сохранить, проверить закрытие или ошибку сервера. */
public class ContactModal {

    // Локаторы полей ввода
    private final SelenideElement modalWindow = $("#contactModal");
    private final SelenideElement title = $("#contactModalTitle");
    private final SelenideElement firstNameInput = $("#firstName");
    private final SelenideElement lastNameInput = $("#lastName");
    private final SelenideElement phoneInput = $("#phone");
    private final SelenideElement emailInput = $("#email");
    private final SelenideElement organizationInput = $("#organization");
    private final SelenideElement tagsInput = $("#tags");
    private final SelenideElement errorBox = $("#contact-error");
    private final SelenideElement saveButton = $("#save-contact");

    // fix 2026: wait until the Bootstrap modal has fully opened. Typing during the opening sometimes lost the first
    // field: the form was sent without a name, the page refused it and the window stayed open - the create test
    // failed in about 1 of 8 runs. The first fix waited for the end of the fade-in (opacity 1), but Bootstrap moves
    // the focus into the window a moment later ("shown") and that still ate the first characters now and then
    // (2026 CRM, 1 of ~5 runs). The page marks the window data-ready on "shown" - this is the exact moment.
    private void waitOpened() {
        modalWindow.shouldHave(attribute("data-ready", "true"));
    }

    // Метод, который заполняет ВСЮ форму сразу
    // Это удобнее, чем вызывать 6 методов в тесте
    public void fillForm(String firstName, String lastName, String phone, String email, String organization,
                         String tags) {
        waitOpened();
        firstNameInput.setValue(firstName);
        lastNameInput.setValue(lastName);
        phoneInput.setValue(phone);
        emailInput.setValue(email);
        organizationInput.setValue(organization);
        tagsInput.setValue(tags);
    }

    // 2026 (CRM): the edit form opens filled with the saved values
    public void checkFilledWith(String firstName, String phone) {
        waitOpened();
        title.shouldHave(text("Изменить"));
        firstNameInput.shouldHave(value(firstName));
        phoneInput.shouldHave(value(phone));
    }

    public void setOrganization(String organization) {
        organizationInput.setValue(organization);
    }

    public void clickSave() {
        saveButton.click();
    }

    public void checkIsClosed() {
        modalWindow.shouldNotBe(visible);
    }

    public void checkError(String expected) {
        errorBox.shouldBe(visible).shouldHave(text(expected));
        modalWindow.shouldBe(visible);
    }
}
