# Уточняющие типы в Scala

Статья вышла [в блоге компании "Криптонит" на хабре](https://habr.com/ru/companies/kryptonite/articles/719488/).

Ни один программист не застрахован от ситуации, в которой его программа принимает на вход невалидные значения. 
Будь то пользовательский ввод или сырой массив данных — неважно. 
Главное, что в Scala есть ряд приёмов, позволяющих минимизировать возможность появления таких ошибок. 
Одним из них является использование уточнённых типов данных. 
Они имеют огромное значение, когда речь идёт о надёжности кода, и часто могут использоваться без дополнительных тестов.

Уточнение даёт более строгие, ограниченные типы данных для использования во всём нашем коде. 
Во время синтаксического анализа они гарантируют, 
что ни одной переменной не будет присвоено невалидное (непригодное для дальнейшей обработки) значение. 
Эта идея хорошо разобрана здесь.

По умолчанию в этой статье все примеры разбираются в Scala 3 (версия `3.2.2`) 
и большинство из них дублируются на Scala 2 (версия `2.13.10`).

## Стандартные типы данных и «чистые» классы значений

Набор стандартных типов весьма ограничен и покрывает только самые распространенные ситуации.
Каждый стандартный тип данных - это достаточно общее множество значений и операций над этими значениями.
Возьмем для примера `String` - строковый тип в Scala.
Какое множество значений он представляет?
Да все что угодно: практически все алфавиты мира и всевозможные символы,
абсолютное большинство которых никто никогда в процессе разработки не встречает. Например: `"€‡™µ"`

```dotty
val str: String = "€‡™µ"
```

> Вспомним фразу [Ken Scambler](https://github.com/kenbot), процитированную [вот в этом видео](https://www.youtube.com/watch?v=zExb9x3fzKs&amp;t=52s): валиден ли китайский перевод книг Шекспира в качестве входящего параметра типа `String`?!

В абсолютном большинстве случаев такая "свобода" не нужна.

Давайте, представим, что нам нужно создать множество, которое представляло бы собой всевозможные имена людей,
написанные кириллицей и начинающиеся с заглавной буквы,
для дальнейшего использования.

Например, следующий вариант позволителен - `Алёна`,
а вот такие варианты - нет: `€‡™µ`, `12345`, `Alyona`, `Алёна18`, `алёна`.

Но все перечисленные невалидные варианты - это `String`.
Получается, что этот тип описывает не только нужное нам множество, но ещё и множество невалидных вариантов,
что нас не устраивает.

Как можно более четко сформулировать необходимое множество значений?

Псевдонимы типов и "чистые" case классы (или [классы значений](https://docs.scala-lang.org/overviews/core/value-classes.html))
не подходят, потому что они представляют собой только "оболочку" над `String`,
и по-прежнему позволяют "подложить" невалидное значение.

```dotty
opaque type Name = String
val name: Name = "€‡™µ"
// name: String = "€‡™µ"
```

[Пример в Scastie](https://scastie.scala-lang.org/j3H5VznPQUOz6ylAQgFMoA)

[Тот же пример в Scastie на Scala 2](https://scastie.scala-lang.org/4ojla7AbTCe4lw8EdHdTMw)

```dotty
case class Name(value: String)
val name: Name = Name("€‡™µ")
// name: Name = Name(value = "€‡™µ")
```

[Пример в Scastie](https://scastie.scala-lang.org/CjZpe7ejSwW724prXkQLqg)

[Тот же пример в Scastie на Scala 2](https://scastie.scala-lang.org/69prW6KjRG6MPcL9fJSObw)

"Стандартное" решение - регулировать создание `Name` путем ограничения видимости конструктора по умолчанию
и определения метода создания экземпляра `Name` в сопутствующем объекте:

```dotty
import scala.util.matching.Regex

final case class Name private (value: String)

object Name:
  private val pattern: Regex = "[А-ЯЁ][а-яё]+".r

  def fromString(str: String): Option[Name] =
    if pattern.matches(str) then Some(Name(str))
    else None
```

В этом случае нельзя создать невалидное имя напрямую, используя стандартный конструктор:

```dotty
val name: Name = Name("€‡™µ") // не скомпилируется
```

А его использование происходит так, как было задумано:

```dotty
Name.fromString("€‡™µ")     
// res2: Option[Name] = None     
Name.fromString("12345")    
// res3: Option[Name] = None    
Name.fromString("Alyona")   
// res4: Option[Name] = None   
Name.fromString("Алёна18")  
// res5: Option[Name] = None  
Name.fromString("алёна")    
// res6: Option[Name] = None    
Name.fromString("Алёна")    
// res7: Option[Name] = Some(value = Name(value = "Алёна"))   
```

[Пример в Scastie](https://scastie.scala-lang.org/Esu8N76RQO6s0kORDsW1Kg)

> В Scala 2 этот способ можно "взломать" через метод `copy` (в Scala 3 эту лазейку убрали):
>
> `Name.fromString("Алёна").map(_.copy("€‡™µ")) // Some(Name(€‡™µ))`
>
> Для запрета на использование метода `copy` или переопределения через наследование
в Scala 2 требовалось объявлять класс как `sealed abstract`, вот так:
>
> `sealed abstract case class Name private (value: String) extends AnyVal`
>
> [Пример "взлома" через copy в Scala 2 на Scastie](https://scastie.scala-lang.org/JjnQcld3S9iPVoz1isQKqA)

## Уточняющие типы

Ещё одним способом решения заданной проблемы могут стать библиотеки для работы с уточняющими типами:

- [**iron**][iron lib] (для Scala 3)
- [**refined**][refined lib] (для Scala 2)

В [теории типов](https://en.wikipedia.org/wiki/Type_theory)
[уточняющий тип (refinement type)](https://en.wikipedia.org/wiki/Refinement_type) —
это тип, снабженный предикатом, который предполагается верным для любого элемента уточняемого типа.
Например, натуральные числа больше 5 могут быть описаны так:

\\(f: \mathbb{N} \to \\{ n \in \mathbb{N} | n > 5 \\}\\)

Т.о. уточняющий тип - это базовый тип + предикат,
а значения уточняющего типа - это все значения базового типа, удовлетворяющие определенному предикату.

Концепция уточняющих типов была впервые введена Фриманом и Пфеннингом в работе 1991 года ["Уточняющие типы для ML"](https://www.cs.cmu.edu/~fp/papers/pldi91.pdf),
в которой представлена система типов для языка Standard ML.

Самая идея выражения ограничений на уровне типов в виде библиотеки Scala была впервые исследована Flavio W. Brasil
в библиотеке [**bond**](https://github.com/fwbrasil/bond).

И довольно сильно усовершенствована в библиотеке [**refined**][refined lib], которая начиналась как переработка [библиотеки на Haskell Никиты Волкова](http://nikita-volkov.github.io/refined/).

Библиотека [**iron**][iron lib] - это дальнейшее развитие идеи уточненных типов в Scala 3.

Уточнение - это достаточно распространенная и естественная процедура в программировании.

Достаточно взглянуть на [примитивные типы в Scala](https://docs.scala-lang.org/scala3/book/first-look-at-types.html#scalas-value-types):

`Long` (от \\(-2^{63}\\) до \\(2^{63} - 1\\)) ->
`Int` (от \\(-2^{31}\\) до \\(2^{31} - 1\\)) ->
`Short` (от \\(-2^{15}\\) до \\(2^{15} - 1\\)) ->
`Byte` (от \\(-2^{7}\\) до \\(2^{7} - 1\\))

Каждый следующий тип в этом списке уточняет предыдущий.

## Знакомство с библиотеками iron и refined

Давайте рассмотрим решение исходной задачки с помощью **iron** (Scala 3) и **refined** (Scala 2).

Вот так можно объявить уточненный тип с помощью **iron**:

```dotty
import io.github.iltotore.iron.*
import io.github.iltotore.iron.constraint.string.*

opaque type Name = String :| Match["[А-ЯЁ][а-яё]+"]
```

А вот так - с помощью **refined**:

```dotty
import eu.timepit.refined.api.Refined
import eu.timepit.refined.string.MatchesRegex

type Name = String Refined MatchesRegex["[А-ЯЁ][а-яё]+"]
```

Явное присваивание невалидного значения вызовет ошибку компиляции:

```dotty
val name0: Name = "€‡™µ"    // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name1: Name = "12345"   // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name2: Name = "Alyona"  // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name3: Name = "Алёна18" // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name4: Name = "алёна"   // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name5: Name = "Алёна"   // Компиляция проходит успешно
```

[Пример в Scastie для **iron**](https://scastie.scala-lang.org/4zUXqnzARFWscb44XGlLBw)

[Тот же пример в Scastie на Scala 2 для **refined**](https://scastie.scala-lang.org/OwN8IzucSCuJ3LsBmaxL7A)

Библиотеки уточнения также позволяют преобразовывать базовое значение для более удобной работы 
в [`Option[T]`](https://www.scala-lang.org/api/3.2.2/scala/Option.html) (`refineOption` для **iron** / `unapply` в **refined**):

```dotty
val name0: Option[Name] = "€‡™µ".refineOption     // None
val name1: Option[Name] = "12345".refineOption    // None
val name2: Option[Name] = "Alyona".refineOption   // None
val name3: Option[Name] = "Алёна18".refineOption  // None
val name4: Option[Name] = "алёна".refineOption    // None
val name5: Option[Name] = "Алёна".refineOption    // Some("Алёна")
```

[Пример в Scastie для **iron**](https://scastie.scala-lang.org/w6nxgVi4RHySQg6wGglUlQ)

[Тот же пример в Scastie на Scala 2 для **refined**](https://scastie.scala-lang.org/e1JE6BfaRBG8cBAEqvshYg)

и в [`Either[String, T]`](https://www.scala-lang.org/api/3.2.2/scala/util/Either.html), 
где слева будет ошибка валидации, (`refineEither` для **iron** / `from` в **refined**):

```dotty
val name0: Either[String, Name] = "€‡™µ".refineEither     
// Left("Should match [А-ЯЁ][а-яё]+")
val name1: Either[String, Name] = "12345".refineEither    
// Left("Should match [А-ЯЁ][а-яё]+")
val name2: Either[String, Name] = "Alyona".refineEither   
// Left("Should match [А-ЯЁ][а-яё]+")
val name3: Either[String, Name] = "Алёна18".refineEither  
// Left("Should match [А-ЯЁ][а-яё]+")
val name4: Either[String, Name] = "алёна".refineEither    
// Left("Should match [А-ЯЁ][а-яё]+")
val name5: Either[String, Name] = "Алёна".refineEither    
// Right("Алёна")
```

[Пример в Scastie для **iron**](https://scastie.scala-lang.org/cXvITTPiT4a27t8pU9m0fg)

[Тот же пример в Scastie на Scala 2 для **refined**](https://scastie.scala-lang.org/GHkxyKFNRzCttHVgwSiFbw)

#### Предопределенные типы

У библиотек достаточно большой набор предопределенных типов:

- [предопределенные типы в **iron**](https://iltotore.github.io/iron/io/github/iltotore/iron/constraint.html)
- [предопределенные типы в **refined**](https://github.com/fthomas/refined#provided-predicates)

Вот несколько примеров использования библиотек:

- [примеры в **iron**](https://iltotore.github.io/iron/docs/reference/refinement.html)
- [примеры в **refined**](https://github.com/fthomas/refined#more-examples)

## А в чем разница?

Здесь может возникнуть резонный вопрос:
у нас есть два способа определения уточненного типа:

- "стандартный" ---
  `case class Name private (value: String) extends AnyVal`
- через библиотеку **refined** ---
  `type Name = String Refined MatchesRegex["[А-ЯЁ][а-яё]+"]`

А в чем принципиальная разница между этими двумя способами?
Только лишь в удобстве справочника предопределенных типов?

#### Система типов

Важным преимуществом библиотеки **refined** является то, что "типы врать не могут".

При использовании case класса значение имени - это по-прежнему строка:

```dotty
Name.fromString("Алёна").get.value
// val res0: String = Алёна
```

Мы опять получили слишком "широкое" множество значений.
И дальнейшее использование `Name.value` в коде возможно только в качестве `String`.
При этом отброшена потенциально полезная информация о том, какая это строка.

Уточняющий тип же - это конкретный тип:

```dotty
val name: Name = "Алёна"
// val name: Name = Алёна
```

И дальше по коду его можно использовать именно в качестве типа.

Уточненный тип расширяет базовый (в данном случае - `String`)
и его можно использовать там, где ожидается дочерний для базового тип:

```dotty
val name: Name = "Алёна"
def printT[T >: String](t: T): Unit = println(t)
printT(name) // Печатает "Алёна"
```

Есть очень хорошая статья по поводу [важности системы типов][thetypesystem].

#### Проверка во время компиляции

Ещё одним значительным преимуществом является возможность проверки типов во время компиляции.

Как уже было рассмотрено выше:

```dotty
val name0: Name = "€‡™µ"    // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name1: Name = "12345"   // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name2: Name = "Alyona"  // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name3: Name = "Алёна18" // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name4: Name = "алёна"   // Ошибка компиляции: Should match [А-ЯЁ][а-яё]+ 
val name5: Name = "Алёна"   // Компиляция проходит успешно
```

Скомпилируется только последний вариант, потому что строка `"Алёна"` удовлетворяет предикату уточненного типа.

[Пример в Scastie для **iron**](https://scastie.scala-lang.org/4zUXqnzARFWscb44XGlLBw)

[Тот же пример в Scastie на Scala 2 для **refined**](https://scastie.scala-lang.org/OwN8IzucSCuJ3LsBmaxL7A)

Проверка во время компиляции открывает довольно обширные возможности:
как минимум, значительную часть проверок можно переложить с модульных тестов на компилятор.
Что в свою очередь может сэкономить общее время разработки.
[По этому поводу написана отличная статья][tests].

## Уточнение произвольного типа

Уточняющий тип можно создать для любого типа.

Допустим у нас есть тип и некий предикат для значений заданного типа:

```dotty
opaque type Packed = Any

val predicate: Packed => Boolean =
  case str: String => Option(str).exists(_.trim.nonEmpty)
  case num: Int    => num > 0
  case _           => false
```

Уточняющий тип `NonEmpty` для `Packed` можно определить по предикату:

```dotty
import io.github.iltotore.iron.{given, *}
import io.github.iltotore.iron.constraint.all.*

final class NonEmpty

given Constraint[Packed, NonEmpty] with

  override inline def test(value: Packed): Boolean = predicate(value)

  override inline def message: String = "Should be non empty"
```

Здесь в методе `test` определяется предикат, который предполагается верным для всех значений заданного типа.

Метод `message` определяет сообщение об ошибке, если переданное значение не удовлетворяет предикату.

Пример использования уточняющего типа для `Packed`:

```dotty
(null: Packed).refineEither[NonEmpty]     // Left(Should be non empty)
("": Packed).refineEither[NonEmpty]       // Left(Should be non empty)
(" ": Packed).refineEither[NonEmpty]      // Left(Should be non empty)
("   ": Packed).refineEither[NonEmpty]    // Left(Should be non empty)
(0: Packed).refineEither[NonEmpty]        // Left(Should be non empty)
(-42: Packed).refineEither[NonEmpty]      // Left(Should be non empty)
(true: Packed).refineEither[NonEmpty]     // Left(Should be non empty)

("value": Packed).refineEither[NonEmpty]  // Right(value)
(42: Packed).refineEither[NonEmpty]       // Right(42)
```

[Пример в Scastie для **iron**](https://scastie.scala-lang.org/6MsuJONXTHWZcV5h7pLhJQ)

[Тот же пример в Scastie на Scala 2 для **refined**](https://scastie.scala-lang.org/F7Qf7XD8SGKdfVG3OmffDg)

Уточнить можно любой тип, в том числе уточненный - в этом случае он становится базовым для другого типа,
который будет его "уточнять".

В библиотеке **iron** уточнение уточненного типа
равносильно использованию типа `A & B` - коньюнкции предикатов `A` и `B`.

В библиотеке **refined** - `And[A, B]`.

[Пример в Scastie для **iron**](https://scastie.scala-lang.org/QdC8NLLJS8OZLygJaN8pMA)

[Тот же пример в Scastie на Scala 2 для **refined**](https://scastie.scala-lang.org/8rtUUguHSVOrGttlP5J7mQ)

Предельным непустым уточненным типом [является литеральный тип](https://docs.scala-lang.org/sips/42.type.html),
добавленный в версии Scala 2.13.

[Пример в Scastie](https://scastie.scala-lang.org/hEnqG1UxQkGeBpKX8wt40A)

[Тот же пример в Scastie на Scala 2](https://scastie.scala-lang.org/JefKM7P2S3GaJfvxNR9yxg)

## Накопление ошибок валидации

Вариант использования `refineEither`, рассмотренный выше, довольно прост,
и с ним часто сталкиваются разработчики: получение данных от некоего входящего потока.
Но прерывание процесса на первой обнаруженной ошибке нежелательно.
Ведь на ошибки можно быстро реагировать и решать проблемы входящего потока пачками.
По этой причине просто монадическая композиция цепочек `Either` не подходит.
Другими словами, ["ориентированная на железную дорогу"](https://fsharpforfunandprofit.com/rop/) проверка,
которая останавливается на ошибочном предикате, будет недостаточной.

Давайте рассмотрим проблему накопления ошибок синтаксического анализа/валидации.
Нежелательно связывать этапы проверки одного сообщения с другими монадическими способами,
потому что этот способ возвращал бы только первую из них.
Вместо этого было бы идеально, если бы эти шаги находились на одном уровне.
Надо сохранять все ошибки валидации,
а затем агрегировать результат либо в желаемую форму, если все прошло хорошо,
либо в список ошибок, если хотя бы один шаг не пройден.

Это именно то, что можно сделать с `ValidatedNec` из библиотеки [cats](https://typelevel.org/cats/index.html).

К счастью, **iron** предоставляет расширение [**iron-cats**](https://iltotore.github.io/iron/docs/modules/cats.html),
которое позволяет возвращать шаги проверки `ValidatedNec[String, A]` вместо `Either[String, A]`:

Для библиотеки **refined** есть аналогичное расширение [**refined-cats**][refined cats]:

```dotty
import cats.data.ValidatedNec
import cats.syntax.all.*

import io.github.iltotore.iron.*
import io.github.iltotore.iron.cats.*
import io.github.iltotore.iron.constraint.all.*

import java.util.UUID

opaque type Name = String :| Match["[А-ЯЁ][а-яё]+"]
opaque type Age  = Int :| Interval.Open[7, 77]
opaque type Id   = String :| ValidUUID

final case class Person(name: Name, age: Age, id: Id)

object Person:
  def refine(name: String, age: Int, id: String): ValidatedNec[String, Person] =
    (
      name.refineValidatedNec[Match["[А-ЯЁ][а-яё]+"]],
      age.refineValidatedNec[Interval.Open[7, 77]],
      id.refineValidatedNec[ValidUUID]
    ).mapN(Person.apply)
```

Метод `Person.refine` делает именно то, что нужно:
применяет все предикаты к входным данным для их проверки,
а также возвращает более конкретные типы, с которыми можно более безопасно работать в будущем:

```dotty
Person.refine("Андрей", 50, UUID.randomUUID().toString)
// Valid(Person(Андрей,50,fccec68b-cefd-45e8-ae57-b8cdd3fa3cb8))
```

А так как мы используем [Applicative](https://typelevel.org/cats/typeclasses/applicative.html),
то всегда будут выполняться все этапы "уточнения",
и в случае неудачи некоторых из них их ошибки будут накапливаться в `NonEmptyChain`:

```dotty
Person.refine("Andrew", 150, "id")
// Invalid(Chain(
//   "Should match [А-ЯЁ][а-яё]+", 
//   "Should be included in (7, 77)", 
//   "Should be an UUID"
// ))
```

[Пример в Scastie для **iron**](https://scastie.scala-lang.org/4seolbH9SXeHosgAUNDzFw)

[Тот же пример в Scastie на Scala 2 для **refined**](https://scastie.scala-lang.org/roViFMw2SsaCWXB1vkMDdA)

## Итоги обзора библиотек уточенных типов **iron** и **refined**

Подведем краткие итоги обзора библиотек **iron** и **refined**:

- К основным преимуществам библиотек относится:
    - Система типов
    - Отлов ошибок во время компиляции
    - Единая декларативная валидация
- К недостаткам:
    - При использовании нотации инфиксного типа необходимо проявлять осторожность
        и использовать скобки или неинфиксное определение типа (только у **refined**):
        - ~~String Refined XXX And YYY~~
        - `String Refined And[XXX, YYY]`
        - `String Refined (XXX And YYY)`
    - Сообщения об ошибках валидации не всегда понятны
- У библиотек **iron** и **refined** есть альтернативы:
    - [Bond](https://github.com/fwbrasil/bond)
    - [Scalactic](https://www.scalactic.org/)
- Интеграция с другими библиотеками:
    - [**iron**](https://iltotore.github.io/iron/docs/modules/index.html)
    - [**refined**](https://github.com/fthomas/refined#using-refined)

## Границы применимости

Методов борьбы с ошибками в программном обеспечении очень много ввиду критичности проблемы. 
Тестирование программного обеспечения является важным (если не самым важным) этапом выпуска продукта. 
Почти в каждой компании есть выделенное подразделение QA, порой по численности, 
знаниям и компетентности не уступающее подразделению разработки. 
Кодовая база тестов иногда превышает тестируемый код.

Уточнённые типы — безусловно не панацея, но ещё один способ повысить качество выпускаемого продукта. 
Однако необходимо помнить, что _больше — не всегда лучше_, когда дело доходит до набора текста. 
Иногда лучше оставить универсальный тип или обобщить его до чего-то более простого, 
когда нижестоящая логика на самом деле не требует уточнения этого типа.

В противном случае ваша логика становится тесно связанной с тем, что вы делаете в данный момент, 
и вы теряете возможность повторного использования, которая так дорога функциональным программистам.

Эмпирическое правило таково: _всегда кодируйте то, что нужно вашей логике, а не только то, что вы можете_. 
Да, и не бойтесь ослаблять ограничения в дальнейшем!


---

**Ссылки** (в алфавитном порядке):

- [iron lib][iron lib]
- [refined lib][refined lib]
- Видео:
    - [Better types = fewer tests - Raúl Raja](https://www.youtube.com/watch?v=TScwxX62uig)
    - [Combining Refined Types with Type Class Derivation in Scala - Lawrence Carvalho](https://www.youtube.com/watch?v=Hq2QWbUXKbE&amp;t)
    - [Decorate your types with refined - Frank Thomas](https://www.youtube.com/watch?v=zExb9x3fzKs)
    - [Defusing the configuration time bomb with PureConfig and Refined - Leif Wickland](https://www.youtube.com/watch?v=NjqRi-cF3-g)
    - [Enhancing the type system with Refined Types - Juliano Alves](https://www.youtube.com/watch?v=Fx8WXcAZWuk)
    - [First-class Logical Refinement Types for Scala by Matt Bovel (#ScalaDays)](https://www.youtube.com/watch?v=rz1BSf_tT58&list=PLSwkkO70hN24&index=3)
    - [How to Build a Functional API - Julien Truffaut](https://www.youtube.com/watch?v=__zuECMFCRc)
    - [How to write library docs | Iron review](https://www.youtube.com/watch?v=4pq1elOap9k)
    - [Get more clarity with opaque types in Scala 3 by Magda Stożek (Scalar Conference 2023)](https://www.youtube.com/watch?v=b2_8WssfNiA)
    - [Getting Started with #refined - DevInsideYou](https://www.youtube.com/watch?v=aZsmapo1afQ)
    - [Let The Compiler Help You: How To Make The Most Of Scala’s Typesystem - Markus Hauck](https://www.youtube.com/watch?v=hhXPeuJohM4)
    - [Literal types, what they are good for? - Tamer Abdulradi](https://slideslive.com/38907881/literal-types-what-they-are-good-for)
    - [Opaque types: understanding SIP-35 – Erik Osheim](https://www.youtube.com/watch?v=3a5oE3p3jDA)
    - [Refined types for validated configurations – Viktor Lövgren](https://www.youtube.com/watch?v=C3ciegxMAqA)
    - [Refined types in Scala - Rock the JVM](https://www.youtube.com/watch?v=IDrGbsupaok)
    - [Refinement Types - Tipagem ainda mais forte para Scala - Marcelo Gomes](https://www.youtube.com/watch?v=Zq4rkWs_ybA)
    - [Security with Scala: Refined Types and Object Capabilities - Will Sargent](https://slideslive.com/38908776/security-with-scala-refined-types-and-object-capabilities)
    - [Strings are Evil: Methods to hide the use of primitive types - Noel Welsh](https://slideslive.com/38908213/strings-are-evil-methods-to-hide-the-use-of-primitive-types)
    - [Why types matter - Gabriel Volpe](https://www.youtube.com/watch?v=n1Y2V4zCZdQ)
- Статьи:
    - [A simple trick to improve type safety of your Scala code - Marcin Kubala](https://blog.softwaremill.com/a-simple-trick-to-improve-type-safety-of-your-scala-code-ba80559ca092)
    - [How we used Refined to improve type safety and error reporting in Scala - Bertrand Junqua](https://engineering.contentsquare.com/2021/scala-refined-types/)
    - [Lightweight Non-Negative Numerics for Better Scala Type Signatures - Erik Erlandson](http://erikerlandson.github.io/blog/2015/08/18/lightweight-non-negative-numerics-for-better-scala-type-signatures/)
    - [On Eliminating Error in Distributed Software Systems - Colin Breck][thetypesystem]
    - [Parse, don’t validate - Alexis King][parse, don’t validate]
    - [Practical uses for Unboxed Tagged Types](https://etorreborre.blogspot.com/2011/11/practical-uses-for-unboxed-tagged-types.html)
    - [Refined types in Scala - Daniel Ciocîrlan](https://blog.rockthejvm.com/refined-types/)
    - [Refined types in Scala: the Good, the Bad and the Ugly - Manuel Rodríguez](https://medium.com/swlh/refined-types-the-good-the-bad-and-the-ugly-ee971e5d9137)
    - [Refined types, what are they good for? - Malcolm](https://beyondthelines.net/programming/refined-types/)
    - [Refined типы в Scala - hakain](https://habr.com/ru/articles/574080/)
    - [Refinement types in practice - Peter Mortier](https://kwark.github.io/refined-in-practice-bescala/#1)
    - [Refining your data from configuration to database - Pere Villega](https://underscore.io/blog/posts/2017/03/07/refined-data-config-database.html)
    - [SMT-Based Checking of Predicate-Qualified Types for Scala by Schmid, Kuncak](http://lara.epfl.ch/~kuncak/papers/SchmidKuncak16CheckingPredicate.pdf)
    - [Tests - can we have too many? - Jack Low][tests]
    - [Type safety with Iron - Michał Pawlik](https://blog.michal.pawlik.dev/posts/scala/iron/)
    - [Type safety with refined - Michał Pawlik](https://blog.michalp.net/posts/scala/refined/)
    - [Validate Service Configuration in Scala - Alexey Novakov](https://medium.com/se-notes-by-alexey-novakov/validate-service-configuration-in-scala-85f661c4b5a6)
    - [Wtf is Refined? - Methrat0n](https://medium.com/@Methrat0n/wtf-is-refined-5008eb233194)


[iron lib]: https://github.com/Iltotore/iron
[refined lib]: https://github.com/fthomas/refined
[refined cats]: https://index.scala-lang.org/fthomas/refined/artifacts/refined-cats?pre-releases=false
[conversion]: refined/conversionInScala3
[thetypesystem]: https://blog.colinbreck.com/on-eliminating-error-in-distributed-software-systems/
[tests]: https://github.com/wjlow/blog/blob/3c27de716b40660801e68561252883fd0428395e/Tests.md
[parse, don’t validate]: https://lexi-lambda.github.io/blog/2019/11/05/parse-don-t-validate/
