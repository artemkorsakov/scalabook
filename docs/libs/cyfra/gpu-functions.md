# GPU-функции

Самый простой способ использовать библиотеку Cyfra — с помощью `GFunction`. 
По сути, это функция, которая принимает любые входные данные, выполняет их на GPU и возвращает результат.

```dotty
import scala.language.implicitConversions
import io.computenode.cyfra.dsl.{*, given}
import io.computenode.cyfra.foton.GFunction
import io.computenode.cyfra.runtime.VkCyfraRuntime

@main
def multiplyByTwo(): Unit =
  VkCyfraRuntime.using:
    val input = (0 until 256).map(_.toFloat).toArray

    val doubleIt: GFunction[GStruct.Empty, Float32, Float32] = GFunction: x =>
      x * 2.0f

    val result: Array[Float] = doubleIt.run(input)

    println(s"Output: ${result.take(10).mkString(", ")}...")
```

`doubleIt.run(input)` просто возьмёт переданные входные данные и выполнит над ними GFunction. 
В результате мы получим массив чисел с плавающей запятой, каждое из которых является удвоенным элементом входного массива.

## DSL Cyfra

Используя Cyfra, вы попадаете в мир значений, полностью отделённых от обычных значений Scala. `Float` становится `Float32`, `Double` — `Float64` и так далее. Ниже приведена таблица с дополнительными примерами. Это не все типы, но здесь перечислены наиболее важные базовые типы (`Float32`, `Int32`, `GBoolean` и т. д.). Любые базовые типы могут использоваться с векторами. Кроме того, любые типы можно объединять в `GStruct` (включая другие `GStruct`).

| Тип Scala                      | Тип Cyfra              |
|--------------------------------|------------------------|
| `Float`                        | `Float32`              |
| `Double`                       | `Float64`              |
| `Int`                          | `Int32`                |
| `Int`                          | `UInt32` (беззнаковый) |
| `Boolean`                      | `GBoolean`             |
| `(Float, Float)`               | `Vec2[Float32]`        |
| `(Float, Float, Float, Float)` | `Vec4[Float32]`        |
| `(Int, Int)`                   | `Vec2[Int32]`          |

Используемые операторы остаются теми же, но помните: чтобы операция выполнялась на GPU, в ней должен участвовать тип-значение Cyfra.

## Использование униформов

В предыдущем примере `GFunction` принимала на вход только массив чисел с плавающей запятой. 
Однако существует способ передавать дополнительные параметры в каждый запуск. 
Это связано с первым параметром типа `GFunction`, который в предыдущем примере был установлен в `GStruct.Empty`. 
Это структура униформ, которую можно предоставить для каждой `GFunction`.

```dotty
case class FunctionParam(a: Float32) extends GStruct[FunctionParam]

@main
def multiplyByTwo(): Unit =
  VkCyfraRuntime.using:
    val input = (0 until 256).map(_.toFloat).toArray

    val doubleIt: GFunction[FunctionParam, Float32, Float32] = GFunction:
      (params: FunctionParam, x: Float32) =>
        x * params.a

    val params = FunctionParam(2.0f)

    val result: Array[Float] = doubleIt.run(input, params)

    println(s"Output: ${result.take(10).mkString(", ")}...")
```

Как видно, лямбда в `GFunction` принимает `FunctionParam`. 
Case class `GStruct` может быть любым произведением любых значений Cyfra (включая другие структуры).

## If-else превращается в when-otherwise

Поскольку в Cyfra мы живём в другом (GPU) мире, необходимо использовать альтернативные управляющие конструкции. Самая базовая из них — `when`(-`elseWhen`-)`otherwise`:
```dotty
val multiplyIt: GFunction[FunctionParam, Float32, Float32] = GFunction: 
  (params: FunctionParam, x: Float32) =>
    when(x < 100f):
      x * params.a
    .elseWhen(x < 200f):
      x * params.a * 2f
    .otherwise:
      x * params.a * 4f
```

## GSeq

Для итераций и представления коллекций Cyfra предлагает тип `GSeq`. Он соответствует `LazyList` из Scala — лениво вычисляемой последовательности, которую можно преобразовывать и потреблять знакомыми функциональными операциями.

### Создание GSeq

Используйте `GSeq.gen`, чтобы создать последовательность, указав начальное значение и функцию, которая порождает следующий элемент:

```dotty
// Создание из известного списка элементов
val colors = GSeq.of(List(red, green, blue))

// Генерация целых чисел: 0, 1, 2, 3, ...
val integers = GSeq.gen[Int32](0, n => n + 1)

// Генерация пар, подобных числам Фибоначчи, с помощью Vec2: (0,1), (1,1), (1,2), (2,3), ...
val fibonacci = GSeq.gen[Vec2[Float32]]((0.0f, 1.0f), pair => (pair.y, pair.x + pair.y))

// Итерация множества Мандельброта: z = z² + c
val mandelbrot = GSeq.gen(
  vec2(0.0f, 0.0f), 
  z => vec2(z.x * z.x - z.y * z.y + c.x, 2.0f * z.x * z.y + c.y)
)
```

Перед потреблением `GSeq` всегда необходимо вызывать `.limit(n)`, 
чтобы задать максимальное число итераций (бесконечные последовательности на GPU не поддерживаются).

### Map, filter, takeWhile

Преобразуйте и фильтруйте последовательности знакомыми операциями:

```dotty
// Map: преобразование каждого элемента
val doubled = GSeq.gen[Int32](0, _ + 1).limit(100).map(_ * 2)

// Filter: оставляет только подходящие элементы
val evens = GSeq.gen[Int32](0, _ + 1).limit(100).filter(n => n.mod(2) === 0)

// TakeWhile: останавливается, когда условие становится ложным
val underTen = GSeq.gen[Int32](0, _ + 1).limit(100).takeWhile(_ < 10)
```

Их можно объединять в цепочки:

```dotty
// Итерация множества Жюлиа́: итерируем до выхода за пределы или лимита
val uv = vec2(???, ???)
val const = vec2(???, ???)

val iterations = GSeq
  .gen(uv, v => ((v.x * v.x) - (v.y * v.y), 2.0f * v.x * v.y) + const)
  .limit(1000)
  .map(length)         // Преобразование в величину
  .takeWhile(_ < 2.0f) // Остановка, когда величина превысит 2  
```

### Fold, count, lastOr

Терминальные операции потребляют последовательность и возвращают результат:

```dotty
// Count: количество элементов, прошедших через последовательность
val iterationCount: Int32 = GSeq
  .gen(vec2(0f, 0f), z => vec2(z.x*z.x - z.y*z.y + c.x, 2f*z.x*z.y + c.y))
  .limit(256)
  .takeWhile(z => z.x*z.x + z.y*z.y < 4.0f)
  .count

// Fold: свёртка с аккумулятором
val sum: Int32 = GSeq.gen[Int32](1, _ + 1).limit(10).fold(0, _ + _)

// LastOr: получение конечного элемента (или значения по умолчанию, если последовательность пуста)
val finalValue: Int32 = GSeq.gen[Int32](0, _ + 1).limit(10).lastOr(0)
```

> Каждая `GSeq` должна иметь жёсткий `limit` максимального числа элементов, которые она может содержать.

## Пример использования

`GFunction` может быть простой конструкцией, но её достаточно, чтобы ускорить многие приложения. Пример — трассировщик лучей, который на ЦП выполнялся бы очень долго. Вот реализация трассировщика лучей с Cyfra:

![Анимированная трассировка лучей](https://github.com/user-attachments/assets/3eac9f7f-72df-4a5d-b768-9117d651c78d)

---

**Ссылки:**

- [Cyfra][cyfra]
- [GitHub](https://github.com/computenode/cyfra)
- [ImageRtRenderer.scala](https://github.com/ComputeNode/cyfra/blob/cab6b4cae3a3402a3de43272bc7cb50acf5ec67b/cyfra-foton/src/main/scala/io/computenode/cyfra/foton/rt/ImageRtRenderer.scala)
- [RtRenderer.scala](https://github.com/ComputeNode/cyfra/blob/cab6b4cae3a3402a3de43272bc7cb50acf5ec67b/cyfra-foton/src/main/scala/io/computenode/cyfra/foton/rt/RtRenderer.scala)

[cyfra]: https://cyfra.computenode.io/
