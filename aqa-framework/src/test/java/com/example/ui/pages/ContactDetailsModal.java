package com.example.ui.pages;

import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.CollectionCondition.size;
import static com.codeborne.selenide.Condition.attribute;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

/* Описание (2026): Page Object карточки контакта: данные контакта и журнал общения (добавить запись, проверить
 * список). */
public class ContactDetailsModal {

    private final SelenideElement modalWindow = $("#detailsModal");
    private final SelenideElement name = $("#details-name");
    private final SelenideElement info = $("#details-info");
    private final SelenideElement typeSelect = $("#interaction-type");
    private final SelenideElement noteInput = $("#interaction-note");
    private final SelenideElement addButton = $("#add-interaction");
    private final ElementsCollection entries = $$("#interaction-list li.interaction");

    // the same as in ContactModal: act only when the card is fully open (data-ready is set on "shown")
    public void checkOpenedFor(String expectedName, String expectedInfo) {
        modalWindow.shouldHave(attribute("data-ready", "true"));
        name.shouldHave(text(expectedName));
        info.shouldHave(text(expectedInfo));
    }

    // type: CALL, MESSAGE, MEETING or OTHER; the date stays "today"
    public void addEntry(String type, String note) {
        typeSelect.selectOptionByValue(type);
        noteInput.setValue(note);
        addButton.click();
    }

    public void checkEntries(int count) {
        entries.shouldHave(size(count));
    }

    public void checkLatestEntry(String typeText, String note) {
        entries.first().shouldHave(text(typeText), text(note));
    }
}
