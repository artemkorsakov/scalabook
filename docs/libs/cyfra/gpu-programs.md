# GPU-программы и память

В то время как `GFunction` предоставляет простой интерфейс для выполнения вычислений на GPU, 
`GProgram` и `GBufferRegion` дают больший контроль над управлением GPU-памятью и выполнением программ. 
Это строительные блоки для более сложных GPU-задач.

## GProgram

`GProgram` представляет собой один вычислительный шейдер GPU. Он определяет:

- **Раскладку (Layout)** — какие буферы и униформы нужны программе
- **Диспетчеризацию (Dispatch)** — сколько рабочих групп запустить
- **Тело программы (Body)** — собственно вычисление, выполняемое каждым GPU-потоком

```dotty
import scala.language.implicitConversions

import io.computenode.cyfra.core.GProgram
import io.computenode.cyfra.core.layout.Layout
import io.computenode.cyfra.dsl.{*, given}

case class DoubleLayout(
    input: GBuffer[Float32],
    output: GBuffer[Float32]
) derives Layout

val doubleProgram: GProgram[Int, DoubleLayout] =
  GProgram.static[Int, DoubleLayout](
    layout = size =>
      DoubleLayout(
        input = GBuffer[Float32](size),
        output = GBuffer[Float32](size)
      ),
    dispatchSize = size => size
  ): layout =>
    val idx = GIO.invocationId
    GIO.when(idx < 256):
      val value = layout.input.read(idx)
      layout.output.write(idx, value * 2.0f)
```

В этом фрагменте много элементов, которые могут показаться непривычными, но они будут рассмотрены в этой статье:

 - Что такое раскладка и диспетчеризация?
 - Что такое GIO и его члены, такие как `invocationId`, `when`, `write`, `read`?
 - Как выполняется `GProgram` и как именно она работает?

### Раскладка (Layout)

Раскладка — это case class, содержащий все буферы (`GBuffer`) и униформы (`GUniform`), которые нужны вашей программе. 
Она должна наследовать `Layout`, чтобы Cyfra понимала её структуру.

- `GBuffer[T]` — GPU-буфер, хранящий массив значений типа `T`
- `GUniform[T]` — значение униформы (константа для всех вызовов) типа `T` (должно расширять `GStruct`)

Раскладка — это произведение `GBuffer` и `GUniform`, и она не навязывает никакой структуры. 
Любой из них может быть входом, выходом или некоторым промежуточным шагом вычисления.

### Диспетчеризация и модель выполнения

GPU-программы выполняются параллельно на множестве потоков. Выполнение организовано в иерархию:

1. **Вызовы (потоки)** — отдельные параллельные выполнения тела вашей программы
2. **Рабочие группы** — группы вызовов, которые могут разделять память и синхронизироваться
3. **Диспетчеризация** — общее количество рабочих групп для запуска

При диспетчеризации программы GPU выполняет:

```
Всего вызовов = workgroups.x × workgroups.y × workgroups.z × workgroupSize.x × workgroupSize.y × workgroupSize.z
```

#### `GProgram.static`

Самый простой способ создать программу. 
Вы указываете, сколько элементов обработать, а Cyfra вычисляет количество рабочих групп автоматически:

```dotty
val program = GProgram.static[Int, MyLayout](
  layout = size => MyLayout(...),
  dispatchSize = size => size
): layout =>
  // тело
```

Например, при `dispatchSize = 256` и размере рабочей группы по умолчанию `workgroupSize = (128, 1, 1)`:
- Cyfra вычисляет `workgroups = ((256 + 127) / 128, 1, 1) = (2, 1, 1)`
- Всего вызовов = 2 × 128 = 256 потоков, работающих параллельно

Каждый поток получает уникальный `GIO.invocationId` от 0 до 255.

#### GProgram.apply

Для полного контроля над диспетчеризацией используйте явный API:

```dotty
import io.computenode.cyfra.core.GProgram.{StaticDispatch, DynamicDispatch}

val program = GProgram[Int, MyLayout](
  layout = size => MyLayout(...),
  dispatch = (layout, size) => StaticDispatch(((size + 255) / 256, 1, 1)),
  workgroupSize = (256, 1, 1),
): layout =>
  // тело
```

Варианты диспетчеризации:

- `StaticDispatch(x, y, z)` — фиксированное число рабочих групп, известное на этапе компиляции
- `DynamicDispatch(buffer, offset)` — количество рабочих групп считывается из GPU-буфера в рантайме (для косвенной диспетчеризации)

### GIO — мутирующие операции

`GIO` представляет операции GPU. Поскольку это монада, вы должны компоновать операции с помощью `for`/`yield` или `flatMap`/`map`.

```dotty
layout =>
  val idx = GIO.invocationId
  val in = layout.input.read(idx)
  for
    _ <- layout.outputA.write(idx, value) // Записи в буфер возвращают GIO
    _ <- layout.outputB.write(idx, value * 2.0f)
  yield ()
```

## GBufferRegion

Теперь, когда мы понимаем `GProgram`, нужен способ её выполнения. `GBufferRegion` управляет выделением GPU-памяти и предоставляет структурированный способ:

1. Выделять GPU-буферы
2. Запускать программы, использующие эти буферы
3. Считывать результаты обратно на ЦП

`DoubleProgram` и `DoubleLayout` — это пользовательские определения, показанные в предыдущем разделе. Они определяют вашу собственную программу.

```dotty
import io.computenode.cyfra.core.GBufferRegion
import io.computenode.cyfra.dsl.*
import io.computenode.cyfra.runtime.VkCyfraRuntime

@main
def run(): Unit = VkCyfraRuntime.using:
  val size      = 256
  val inputData = (0 until size).map(_.toFloat).toArray
  val results   = Array.ofDim[Float](size)

  val region = GBufferRegion
    .allocate[DoubleLayout]
    .map: layout =>
      doubleProgram.execute(size, layout)

  region.runUnsafe(
    // Инициализация значений на старте конвейера
    init = DoubleLayout(
      input = GBuffer(inputData),
      output = GBuffer[Float32](size)
    ),
    // Чтение результатов по завершении
    onDone = layout => layout.output.readArray(results)
  )

  println(s"Results: ${results.take(5).mkString(", ")}...")
  // Results: 0.0, 2.0, 4.0, 6.0, 8.0...
```

### Как работает GBufferRegion

1. `allocate[Layout]` — объявляет, какие буферы нужно выделить
2. `map` — связывает операции (например, выполнение программ) над выделенными буферами
3. `runUnsafe` — фактически выделяет GPU-память, выполняет вычисление и очищает ресурсы

Параметр `init` предоставляет начальные данные для буферов:

- `GBuffer(array)` — инициализирует буфер данными из Scala-массива
- `GBuffer[T](size)` — выделяет пустой буфер заданного размера
- `GUniform(value)` — инициализирует униформу значением структуры

Коллбэк `onDone` позволяет считывать результаты:

- `buffer.readArray(targetArray)` — копирует содержимое GPU-буфера в Scala-массив

## Полный пример: параметризованная программа

Вот полный пример с параметром-униформой:

```dotty
import scala.language.implicitConversions

import io.computenode.cyfra.core.{GBufferRegion, GProgram}
import io.computenode.cyfra.core.layout.Layout
import io.computenode.cyfra.dsl.{*, given}
import io.computenode.cyfra.runtime.VkCyfraRuntime

// Определяем структуру для параметров-униформ
case class MulParams(factor: Float32) extends GStruct[MulParams]

// Определяем раскладку программы
case class MulLayout(
  input: GBuffer[Float32], 
  output: GBuffer[Float32], 
  params: GUniform[MulParams]
) derives Layout

// Создаём программу
val mulProgram: GProgram[Int, MulLayout] = GProgram.static[Int, MulLayout](
  layout = size => MulLayout(
    input = GBuffer[Float32](size), 
    output = GBuffer[Float32](size), 
    params = GUniform[MulParams]()
  ),
  dispatchSize = size => size,
): layout =>
  val idx = GIO.invocationId
  GIO.when(idx < 256):
    val value = layout.input.read(idx)
    val factor = layout.params.read.factor
    layout.output.write(idx, value * factor)

@main
def runMultiply(): Unit = VkCyfraRuntime.using:
  val size = 256
  val inputData = (0 until size).map(_.toFloat).toArray
  val results = Array.ofDim[Float](size)

  val region = GBufferRegion
    .allocate[MulLayout]
    .map: layout =>
      mulProgram.execute(size, layout)

  region.runUnsafe(
    init = MulLayout(
      input = GBuffer(inputData),
      output = GBuffer[Float32](size),
      params = GUniform(MulParams(3.0f)), // Умножение на 3
    ),
    onDone = layout => layout.output.readArray(results),
  )
```

В этом примере также видно, как `GUniform` можно использовать для передачи программе одного значения 
(в отличие от `GBuffer`, который представляет массив значений).

## Запуск нескольких программ

Вы можете запускать несколько программ в одном блоке `GBufferRegion.map`. Ключевая идея в том, что `.execute` возвращает раскладку, поэтому вы можете использовать выходные буферы одной программы как входные для следующей.

```dotty
import io.computenode.cyfra.core.{GBufferRegion, GProgram}
import io.computenode.cyfra.core.layout.Layout
import io.computenode.cyfra.dsl.{*, given}
import io.computenode.cyfra.runtime.VkCyfraRuntime

// Программа 1: удваивание входа
case class DoubleLayout(input: GBuffer[Float32], output: GBuffer[Float32])
    derives Layout

val doubleProgram: GProgram[Int, DoubleLayout] =
  GProgram.static[Int, DoubleLayout](
    layout =
      size => DoubleLayout(GBuffer[Float32](size), GBuffer[Float32](size)),
    dispatchSize = size => size
  ): layout =>
    val idx = GIO.invocationId
    GIO.when(idx < 256):
      val value = layout.input.read(idx)
      layout.output.write(idx, value * 2.0f)

// Программа 2: прибавление константы
case class AddParams(addend: Float32) extends GStruct[AddParams]
case class AddLayout(
    input: GBuffer[Float32],
    output: GBuffer[Float32],
    params: GUniform[AddParams]
) derives Layout

val addProgram: GProgram[Int, AddLayout] = GProgram.static[Int, AddLayout](
  layout = size =>
    AddLayout(
      GBuffer[Float32](size),
      GBuffer[Float32](size),
      GUniform[AddParams]()
    ),
  dispatchSize = size => size
): layout =>
  val idx = GIO.invocationId
  GIO.when(idx < 256):
    val value  = layout.input.read(idx)
    val addend = layout.params.read.addend
    layout.output.write(idx, value + addend)

// Объединённая раскладка с промежуточным буфером
case class PipelineLayout(
    input: GBuffer[Float32],
    intermediate: GBuffer[Float32], // Выход программы 1, вход программы 2
    output: GBuffer[Float32],
    addParams: GUniform[AddParams]
) derives Layout

@main
def runPipeline(): Unit = VkCyfraRuntime.using:
  val size      = 256
  val inputData = (0 until size).map(_.toFloat).toArray
  val results   = Array.ofDim[Float](size)

  val region = GBufferRegion
    .allocate[PipelineLayout]
    .map: layout =>
      // Программа 1: input -> intermediate (удваивает значения)
      val afterDouble = doubleProgram.execute(
        size,
        DoubleLayout(layout.input, layout.intermediate)
      )

      // Программа 2: использует intermediate из afterDouble как вход, пишет в output
      val _ = addProgram.execute(
        size,
        AddLayout(afterDouble.output, layout.output, layout.addParams)
      )

      // Возвращает исходную раскладку
      layout

  region.runUnsafe(
    init = PipelineLayout(
      input = GBuffer(inputData),
      intermediate = GBuffer[Float32](size),
      output = GBuffer[Float32](size),
      addParams = GUniform(AddParams(10.0f))
    ),
    onDone = layout => layout.output.readArray(results)
  )
```

В этом примере видно, что введён буфер `intermediate`, который не является ни входом, ни выходом нашего GPU-конвейера. Он просто используется для передачи данных между программами.

## Использование `ByteBuffer` из `java.nio`

Хотя массивы Scala удобны для небольших наборов данных, 
`ByteBuffer` предоставляет более эффективную альтернативу для больших данных или при интеграции с нативными библиотеками.

### Инициализация GBuffer из `ByteBuffer`

Используйте `GBuffer[T](byteBuffer)` для создания буфера из существующих данных:

```dotty
import java.nio.{ByteBuffer, ByteOrder}

val data = (0 until 1024).toArray
val byteBuffer = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder())
byteBuffer.asIntBuffer().put(data)
byteBuffer.flip()

region.runUnsafe(
  init = MyLayout(
    input = GBuffer[Int32](byteBuffer),  // Инициализация из ByteBuffer
    output = GBuffer[Int32](1024),
  ),
  onDone = layout => ...
)
```

### Чтение результатов в `ByteBuffer`

Используйте `buffer.read(byteBuffer)`, чтобы скопировать данные GPU непосредственно в `ByteBuffer`:

```dotty
import java.nio.{ByteBuffer, ByteOrder}

val resultBuffer = ByteBuffer.allocateDirect(1024 * 4).order(ByteOrder.nativeOrder())

region.runUnsafe(
  init = MyLayout(...),
  onDone = layout => layout.output.read(resultBuffer),  // Чтение в ByteBuffer
)

// Доступ к результатам
val intView = resultBuffer.asIntBuffer()
val firstValue = intView.get(0)
```

### Запись на GPU из `ByteBuffer`

Для динамических обновлений используйте `buffer.write(byteBuffer)`:

```dotty
val updateBuffer = ByteBuffer.allocateDirect(1024 * 4).order(ByteOrder.nativeOrder())
updateBuffer.asFloatBuffer().put(newData)
updateBuffer.flip()

// Внутри блока onDone или map:
layout.someBuffer.write(updateBuffer)
```

### Когда использовать `ByteBuffer`

- **Большие наборы данных** — позволяет избежать накладных расходов на копирование массивов
- **Интеграция с нативным кодом** — работает с LWJGL, JNI или файлами с отображением в память
- **Потоковые данные** — повторное использование буферов в нескольких запусках
- **Пользовательские раскладки** — прямой контроль над раскладкой памяти и порядком байтов

Для более сложных композиций с лучшей типобезопасностью и переиспользуемостью см. [GPU-конвейеры](gpu-pipelines.md).

---

**Ссылки:**

- [Cyfra][cyfra]
- [GitHub](https://github.com/computenode/cyfra)

[cyfra]: https://cyfra.computenode.io/
