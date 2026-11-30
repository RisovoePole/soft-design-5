# По умолчанию выполняем запуск
default: run

# Сборка и прогон тестов
build:
    ./gradlew build

# Запуск тестов
test:
    ./gradlew test --rerun-tasks

# Только HTTP-интеграционные тесты
test-http:
    ./gradlew test --tests org.example.PipelineIntegrationTest --rerun-tasks

# Запуск приложения
run:
    ./gradlew run

# Быстрый запуск без повторной очистки (для повседневной разработки)
start:
    ./gradlew run --quiet

# Локальный mock-сервер для requests.http (Ctrl+C для остановки)
serve:
    ./gradlew devServer

# Демо: случайные данные (из общего каталога) -> консоль, JSON
demo:
    ./gradlew run --args='random 10 console json'

# Демо: случайные данные -> файл, текст
demo-text:
    ./gradlew run --args='random 10 file build/demo.txt text'

# Демо: HTTP -> файл, текст (перед запуском: just serve)
demo-http:
    ./gradlew run --args='http http://127.0.0.1:8080/people.json file build/demo-http.txt text'

# Полная очистка и пересборка "с нуля"
rebuild:
    ./gradlew clean build

# Полная проверка с нуля (алиас rebuild)
verify:
    ./gradlew clean build

# Удаление скомпилированных файлов
clean:
    ./gradlew clean
