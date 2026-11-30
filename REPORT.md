# Отчёт по лабораторной работе №5

## Цель работы

Я реализовал систему, которая читает данные из двух разных источников (HTTP-запрос и случайная генерация «на лету»), обрабатывает их, сериализует в один из двух форматов (JSON или простой текст) и записывает результат в другой источник (файл или консоль). Основная цель лабораторной — не просто «сделать конвейер», а разложить его по абстракциям так, чтобы каждая часть отвечала только за одну обязанность, а конкретные реализации выбирались DI-контейнером через фабрики и кастомный scope.

Стек, который я использовал: **Java 21**, **Gradle 8.14.4**, **Google Guice 7.0.0** (DI-контейнер), **Jackson 2.18.2** (разбор JSON из HTTP-ответа и JSON-сериализация), **JUnit 4** (тесты).

---

## 1. Что умеет готовая программа

Я сделал конвейер из четырёх шагов:

1. **Чтение** (`SourceReader`):
   - `HttpSourceReader` делает `GET`-запрос и разбирает JSON-массив объектов `{id, name, age, city}`;
   - `RandomSourceReader` генерирует заданное количество записей с воспроизводимым `seed`;
   - оба источника берут значения из одного общего каталога `PersonCatalog` (`people.json`), поэтому «одни и те же данные» доступны и по HTTP, и из генератора.
2. **Обработка** (`TransformStep` + `ProcessingConductor`):
   - нормализация имён: `"aLICE"` → `"Alice"`, `"jOHN dOE"` → `"John Doe"`;
   - сортировка по возрасту по убыванию.
3. **Сериализация** (`OutputFormat`): JSON (с возможностью pretty-print) или простой текст с настраиваемым разделителем и заголовком.
4. **Запись** (`SourceWriter`): в файл или в консоль.

Конфигурация одного запуска задаётся объектом `RunConfig`: откуда читать, сколько генерировать, куда писать и какой формат использовать. Я помещаю `RunConfig` в кастомный scope `RunScope`, и фабрики DI-контейнера читают его оттуда. Благодаря этому один и тот же `Injector` можно использовать для нескольких запусков с разной конфигурацией — объекты внутри scope не смешиваются.

---

## 2. Структура проекта

```
app/src/main/java/org/example/
├── App.java                         // точка входа, разбор аргументов CLI
├── config/
│   ├── RunConfig.java               // конфигурация одного запуска (record)
│   ├── SourceKind.java              // RANDOM | HTTP
│   └── WriterKind.java              // CONSOLE | FILE
├── di/
│   ├── RunScoped.java               // аннотация кастомного scope
│   ├── RunScope.java                // реализация Scope + ThreadLocal-контекст
│   └── PipelineModule.java          // composition root, все фабрики
├── data/
│   └── PersonCatalog.java           // общий каталог людей из people.json
├── dev/
│   └── MockHttpServer.java          // локальный HTTP-сервер для requests.http
├── format/
│   └── OutputFormat.java            // sealed interface (tagged union): Json | PlainText
├── io/
│   ├── SourceReader.java            // интерфейс входа
│   ├── SourceWriter.java            // интерфейс выхода
│   ├── HttpSourceReader.java
│   ├── RandomSourceReader.java
│   ├── FileSourceWriter.java
│   └── ConsoleSourceWriter.java
├── model/
│   └── Person.java                  // record с данными
├── transform/
│   ├── TransformStep.java           // интерфейс шага обработки
│   ├── PersonTransforms.java        // две статические функции + структуры параметров
│   ├── NormalizeNamesStep.java      // адаптер над статической функцией
│   ├── SortByAgeStep.java           // адаптер над статической функцией
│   └── ProcessingConductor.java     // сервис-дирижёр шагов
└── service/
    └── PipelineService.java         // сервис всей цепочки, создаётся DI-контейнером

app/src/main/resources/
└── people.json                      // канонический набор данных для двух источников

app/src/test/java/org/example/
├── ComponentsTest.java              // тесты функций, адаптеров и форматов
└── PipelineIntegrationTest.java     // интеграционные тесты конвейера

requests.http                        // ручные HTTP-запросы к локальному серверу
```

Отдельно я восстановил `gradle/wrapper/gradle-wrapper.jar` и сделал `gradlew` исполняемым, чтобы команды из `justfile` (`just build`, `just test`, `just run`) работали через wrapper, а не только через системный `gradle`.

---

## 3. Как работает программа по шагам

### Шаг 1. Точка входа создаёт конфигурацию

В `App.main` я разбираю аргументы командной строки (или беру значения по умолчанию), один раз создаю `RunScope` и один раз собираю `Injector`:

```java
RunConfig config = parseArgs(args);
RunScope scope = new RunScope();
Injector injector = Guice.createInjector(new PipelineModule(scope));

try (RunScope.Session session = scope.enter(config)) {
    injector.getInstance(PipelineService.class).execute();
}
```

Поддерживаемые варианты вызова:

```bash
# Прямой запуск через Gradle
./gradlew run                                                   # 5 случайных записей, консоль, JSON
./gradlew run --args="random 10 file out.txt text"
./gradlew run --args="http http://127.0.0.1:8080/people.json file out.json json"
./gradlew run --args="http http://127.0.0.1:8080/people.json console text"

# То же самое удобнее делать через just
just demo                 # случайные данные -> консоль, JSON
just demo-text            # случайные данные -> build/demo.txt, текст
just serve                # поднять локальный mock-сервер (в отдельном терминале)
just demo-http            # HTTP -> build/demo-http.txt, текст
just test-http            # только HTTP-интеграционные тесты
just verify               # полная пересборка и все тесты
```

Для HTTP-источника endpoint должен возвращать JSON-массив вида:

```json
[{"id":1,"name":"aLICE","age":30,"city":"Moscow"}]
```

Локальный сервер `MockHttpServer` отдаёт ровно тот же файл `people.json`, который используют генератор и тесты. Он поднимается командой `just serve` на `http://127.0.0.1:8080`, а запросы к нему для ручной проверки собраны в `requests.http`:

```http
@baseUrl = http://127.0.0.1:8080

### Данные для HttpSourceReader
GET {{baseUrl}}/people.json
Accept: application/json

### Проверка, что сервер жив
GET {{baseUrl}}/health

### Проверка обработки 404
GET {{baseUrl}}/missing
```

Файл `requests.http` открывается в JetBrains HTTP Client или VS Code REST Client — это удобный способ вручную проверить тот же самый dataset, который затем прогоняется через конвейер.

### Шаг 2. Scope открывает контекст запуска

`RunScope` — это реализация `com.google.inject.Scope`. Внутри он хранит текущий `RunConfig` и созданные объекты в `ThreadLocal`, поэтому конфигурация «видна» всем фабрикам, пока запуск активен:

```java
public Session enter(RunConfig config) {
    current.set(new Context(Objects.requireNonNull(config)));
    return current::remove;
}

public RunConfig config() {
    Context context = current.get();
    if (context == null) {
        throw new IllegalStateException("No active run scope. Call scope.enter(config) ...");
    }
    return context.config;
}

@Override
public <T> Provider<T> scope(Key<T> key, Provider<T> unscoped) {
    return () -> {
        Context context = current.get();   // контекст текущего запуска
        T existing = (T) context.instances.get(key);
        if (existing != null) return existing;
        T created = unscoped.get();
        context.instances.put(key, created);
        return created;
    };
}
```

Я намеренно не использовал `Map.computeIfAbsent`: фабрика при создании одного scoped-объекта может запросить другие scoped-объекты того же контекста, и вложенное изменение `HashMap` привело бы к `ConcurrentModificationException`.

Аннотация scope объявлена через `@ScopeAnnotation`:

```java
@Retention(RUNTIME)
@Target({TYPE, METHOD})
@ScopeAnnotation
public @interface RunScoped {}
```

В модуле я связываю аннотацию с реализацией:

```java
@Override
protected void configure() {
    bindScope(RunScoped.class, scope);
    bind(RunScope.class).toInstance(scope);
}
```

Если кто-то попытается получить `PipelineService` вне активного запуска, он получит понятную `ProvisionException` с текстом `No active run scope`. Я покрыл это тестом.

### Шаг 3. Фабрики читают конфигурацию из scope

В `PipelineModule` находятся все решения о конкретных типах. Это и есть инкапсуляция зависимостей через фабрики + паттерн ambient context из статьи, на которую ссылается задание:

```java
@Provides @Singleton
PersonCatalog personCatalog(ObjectMapper mapper) {
    return new PersonCatalog(mapper);   // загружает /people.json один раз
}

@Provides @RunScoped
SourceReader sourceReader(
        RunScope scope, HttpClient client, ObjectMapper mapper, PersonCatalog catalog) {
    RunConfig config = scope.config();
    return switch (config.source()) {
        case RANDOM -> new RandomSourceReader(config.randomCount(), config.randomSeed(), catalog);
        case HTTP   -> new HttpSourceReader(client, config.httpUri(), mapper);
    };
}

@Provides @RunScoped
SourceWriter sourceWriter(RunScope scope) {
    RunConfig config = scope.config();
    return switch (config.writer()) {
        case FILE    -> new FileSourceWriter(config.outputPath());
        case CONSOLE -> new ConsoleSourceWriter(System.out);
    };
}

@Provides @RunScoped
OutputFormat outputFormat(RunScope scope) {
    return scope.config().format();
}
```

`HttpClient` и `ObjectMapper` тоже создаются контейнером (`@RunScoped` и `@Singleton` соответственно) и языком фактически «внедряются как сервисы», а не создаются внутри читателя.

### Шаг 4. Формат — закрытый tagged union

Я не стал делать формат строкой или перечислением с `if/else`. Вместо этого я объявил `sealed interface OutputFormat` с двумя вариантами. Каждый вариант хранит именно тот контекст, который нужен для сериализации:

```java
public sealed interface OutputFormat permits OutputFormat.Json, OutputFormat.PlainText {
    String format(List<Person> people);

    record Json(boolean pretty) implements OutputFormat { ... }

    record PlainText(String delimiter, boolean header) implements OutputFormat { ... }
}
```

Это закрытый вариант абстракции: компилятор знает все возможные случаи, поэтому в `App.describe` я использую исчерпывающий `switch` без `default`:

```java
String format = switch (config.format()) {
    case OutputFormat.Json json -> "JSON (pretty=" + json.pretty() + ")";
    case OutputFormat.PlainText text ->
            "TEXT (delimiter='" + text.delimiter() + "', header=" + text.header() + ")";
};
```

Добавить новый формат (например, CSV) можно, добавив новый `record` в список `permits`, не переписывая конвейер.

### Шаг 5. Обработка: статические функции, параметры, адаптеры, дирижёр

Две чистые статические функции работают с `List<Person>` (аналог `IEnumerable<>` в Java). Все их зависимости вынесены в record-параметры:

```java
public record NormalizeParams(Locale locale) {}
public record SortParams(Comparator<Person> comparator, boolean descending) {}

public static List<Person> normalizeNames(List<Person> people, NormalizeParams params) { ... }
public static List<Person> sortByAge(List<Person> people, SortParams params) { ... }
```

Чтобы эти функции можно было внедрить через DI, я сделал адаптеры `NormalizeNamesStep` и `SortByAgeStep`, реализующие `TransformStep`. Сервис `ProcessingConductor` хранит шаги в поле и просто выполняет их по очереди:

```java
@Inject
public ProcessingConductor(List<TransformStep> steps) {
    this.steps = List.copyOf(steps);
}

public List<Person> execute(List<Person> people) {
    List<Person> result = people;
    for (TransformStep step : steps) result = step.apply(result);
    return result;
}
```

Список шагов собирается отдельной фабрикой в модуле: нормализация с `Locale.ROOT`, сортировка компаратором `Comparator.comparingInt(Person::age)` в убывающем порядке.

### Шаг 6. Сервис всей цепочки

Верхний дирижёр `PipelineService` тоже создаётся контейнером и имеет ровно один публичный метод:

```java
@RunScoped
public final class PipelineService {
    private final SourceReader reader;
    private final ProcessingConductor processing;
    private final OutputFormat format;
    private final SourceWriter writer;

    @Inject
    public PipelineService(SourceReader reader, ProcessingConductor processing,
                           OutputFormat format, SourceWriter writer) { ... }

    public void execute() {
        List<Person> raw = reader.read();
        List<Person> processed = processing.execute(raw);
        String payload = format.format(processed);
        writer.write(payload);
    }
}
```

Поток данных можно изобразить так:

```mermaid
flowchart LR
    A[App: RunConfig] --> B[RunScope.enter]
    B --> C[Guice Injector]
    C -->|@Provides читают scope.config| D[PipelineService]
    D --> E[SourceReader: HTTP / Random]
    E --> F[ProcessingConductor: normalize + sort]
    F --> G[OutputFormat: Json / PlainText]
    G --> H[SourceWriter: File / Console]
```

---

## 4. Как здесь применены концепты из задания

| Концепт | Где у меня реализовано |
|---|---|
| Переменная | Локальные `raw`, `processed`, `payload` в `PipelineService.execute()` |
| Функция | `PersonTransforms.normalizeNames`, `PersonTransforms.sortByAge`, `OutputFormat.format` |
| Класс | `HttpSourceReader`, `FileSourceWriter`, `ProcessingConductor`, `PipelineService` |
| Модуль | `PipelineModule` — composition root, плюс пакеты `io`, `format`, `transform`, `di` |
| Инкапсуляция данных | `record Person`, `record RunConfig` — неизменяемые данные без лишней логики |
| Инкапсуляция операций | `SourceReader.read()`, `SourceWriter.write()`, `TransformStep.apply()` |
| Прямые параметры | `NormalizeParams`, `SortParams` у статических функций |
| Конфигурация | `RunConfig`, доступный фабрикам через `RunScope` |
| Сервисы | `HttpClient`, `ObjectMapper`, `PersonCatalog`, `ProcessingConductor` |
| IoC / DI | `@Inject`-конструкторы, `@Provides`-методы, `Guice.createInjector(...)` |
| Dependency inversion | `PipelineService` зависит от интерфейсов/абстракций, а не от `HttpSourceReader` или `FileSourceWriter` |
| Scope + фабрики | `@RunScoped`, `bindScope`, чтение `scope.config()` внутри `@Provides` |
| Tagged union | `sealed interface OutputFormat` с вариантами `Json` и `PlainText` |
| Adapter | `NormalizeNamesStep`, `SortByAgeStep` оборачивают статические функции |
| Conductor / pipeline | `ProcessingConductor` и `PipelineService` хранят зависимости в полях и выполняют шаги |
| Single Responsibility | Читатель только читает, писатель только пишет, формат только сериализует, шаг только преобразует, дирижёр только выполняет шаги |

Отдельно про Single Responsibility: я специально не складывал сериализацию в `SourceWriter`. Писатель получает уже готовую строку `payload`, а формат не знает, куда эта строка попадёт. Поэтому смена формата не требует изменения писателя, а смена писателя — изменения формата.

---

## 5. Пример работы

Демо на случайных данных из общего каталога:

```bash
$ just demo
Pipeline: RANDOM -> CONSOLE [JSON (pretty=true)]
[ {
  "id" : 1,
  "name" : "Carol",
  "age" : 45,
  "city" : "Sochi"
}, {
  "id" : 4,
  "name" : "Carol",
  "age" : 45,
  "city" : "Sochi"
}, ... ]
```

Демо с записью в файл в текстовом формате:

```bash
$ just demo-text
Pipeline: RANDOM -> FILE [TEXT (delimiter=';', header=true)]

$ head -3 build/demo.txt
id;name;age;city
1;Carol;45;Sochi
4;Carol;45;Sochi
```

Демо на HTTP-источнике (в другом терминале должен работать `just serve`):

```bash
$ just demo-http
Pipeline: HTTP -> FILE [TEXT (delimiter=';', header=true)]

$ cat build/demo-http.txt
id;name;age;city
3;Carol;45;Sochi
5;Eve;38;Moscow
1;Alice;30;Moscow
4;Dave;27;Novosibirsk
6;Frank;22;Kazan
2;Bob;18;Kazan
```

Видно, что оба источника выдают значения из одного и того же набора данных, имена приведены к нормальному виду, а записи отсортированы по возрасту по убыванию.

---

## 6. Тестирование

Я написал 10 тестов, которые разделены на два класса.

`ComponentsTest` проверяет отдельные элементы:

- статическая нормализация использует переданный `Locale`;
- сортировка учитывает флаг `descending`;
- адаптеры корректно оборачивают статические функции в шаги;
- вариант `Json` уважает флаг `pretty`;
- вариант `PlainText` уважает разделитель и заголовок;
- **`randomSourceUsesTheSameCatalogAsHttpSource`** — проверяю, что генератор берёт имена, возрасты и города ровно из того же каталога `people.json`, который отдаёт HTTP-сервер.

`PipelineIntegrationTest` проверяет всю цепочку:

- **`httpToPlainTextFileAppliesProcessingSteps`** — поднимаю локальный `HttpServer` (чтобы тест не зависел от внешнего интернета), отдаю ему JSON из того же `PersonCatalog`, что и `requests.http`, затем запускаю конвейер с текстовым форматом и сверяю содержимое файла: заголовок, порядок строк и нормализованные имена;
- **`randomToJsonFileUsesConfiguredFormatAndSharedCatalog`** — генерирую 6 записей с фиксированным `seed`, читаю получившийся JSON через Jackson и проверяю количество, уникальность id, регистр имён, порядок возрастов и принадлежность каждой записи общему каталогу;
- **`sameInjectorKeepsTwoRunsIsolated`** — два последовательных запуска с одним и тем же `Injector`, но с разными конфигурациями; проверяю, что сервисы разные и что форматы/выходы не «протекли» между запусками;
- **`scopedServiceFailsFastOutsideOfRun`** — проверяю, что вне активного scope получение сервиса приводит к `ProvisionException`, а не к тихой работе с неверной конфигурацией.

Команда проверки:

```bash
$ just build      # или ./gradlew build
...
10 tests completed, 0 failed
BUILD SUCCESSFUL
```

Отдельно можно прогнать только HTTP-тесты командой `just test-http` — это удобно, когда я меняю `MockHttpServer` или `requests.http`.

---

## 7. Вывод

Я реализовал конвейер, в котором каждая часть системы имеет одну ответственность и отделена от остальных абстракцией. DI-контейнер Guice собирает граф зависимостей, а кастомный scope используется как контейнер конфигурации текущего запуска: фабрики читают `RunConfig` через `scope.config()` и выбирают конкретные реализации источника, формата и писателя. Формат выполнен в виде закрытого tagged union на `sealed interface`, за счёт чего компилятор помогает обработать все варианты, а добавление новых форматов не ломает остальной код.

На практике я убедился, что сочетание DI и scope решает проблему «конфигурация размазана по конструкторам»: сервис верхнего уровня не знает, откуда взялись его зависимости, и в то же время разные запуски с одним контейнером не влияют друг на друга. Статические функции с record-параметрами остаются простыми для тестирования, а адаптеры позволяют подключить их к контейнеру без изменения самих функций.

Я также вынес данные в единый каталог `people.json`: HTTP-сервер, генератор, `requests.http` и тесты работают с одним и тем же набором записей. Благодаря этому ручная проверка в HTTP-клиенте и автоматический тест проверяют одинаковое поведение конвейера на одинаковых входных данных.
