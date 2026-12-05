# 1. Берем за основу готовый образ Linux с Java 8 и Tomcat 9
# fix 2026: tomcat:9.0-jdk8-openjdk is built on the "openjdk" image, which is no longer updated (no security
# fixes since 2022); the same Tomcat 9 + Java 8 on Eclipse Temurin is maintained
FROM tomcat:9.0-jdk8-temurin

# --- ВСТАВКА НАЧАЛО ---
# Обновляем списки пакетов и устанавливаем curl для healthcheck'а
RUN apt-get update && apt-get install -y curl
# --- ВСТАВКА КОНЕЦ ---

# 2. (Опционально) Удаляем стандартное приложение Tomcat "ROOT", чтобы наше стало главным
RUN rm -rf /usr/local/tomcat/webapps/ROOT

# 3. Копируем наш WAR файл внутрь контейнера
# Мы переименовываем его в ROOT.war, чтобы приложение открывалось по адресу localhost:8080/ (без префикса)
COPY backend-app/target/employee-app.war /usr/local/tomcat/webapps/ROOT.war

# 4. Говорим Докеру, что контейнер будет слушать порт 8080
EXPOSE 8080

# 5. Команда запуска Tomcat (она уже есть в базовом образе, но для ясности оставим)
CMD ["catalina.sh", "run"]
