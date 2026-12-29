# GPU-конвейеры с GExecution

Когда нужно выполнить несколько GPU-программ последовательно, обмениваясь данными между ними, 
`GExecution` предоставляет композируемый способ построения GPU-конвейеров. 
Большое преимущество в том, что такие конвейеры, даже очень сложные, материализуются как один на GPU 
и будут синхронизироваться и передавать данные без каких-либо операций на стороне ЦП. 
Это значительно повышает производительность вычислений.

## Что такое GExecution?

`GExecution` представляет собой последовательность GPU-операций, которые можно компоновать между собой. 
Это монадическая абстракция, позволяющая:

- Объединять несколько `GProgram` в цепочку
- Разделять буферы между стадиями конвейера
- Преобразовывать параметры и раскладки между программами

Каждый `GProgram` также является `GExecution`, поэтому они напрямую компонуются.

## Построение простого конвейера

Построим конвейер, который удваивает значения, а затем прибавляет константу:

```dotty
import io.computenode.cyfra.core.{GBufferRegion, GExecution, GProgram}
import io.computenode.cyfra.core.GProgram.StaticDispatch
import io.computenode.cyfra.core.layout.Layout
import io.computenode.cyfra.dsl.{*, given}
import io.computenode.cyfra.runtime.VkCyfraRuntime

// Шаг 1: определим отдельные программы

case class DoubleLayout(input: GBuffer[Float32], output: GBuffer[Float32]) derives Layout

val doubleProgram: GProgram[Int, DoubleLayout] = GProgram[Int, DoubleLayout](
  layout = size => DoubleLayout(
    input = GBuffer[Float32](size), 
    output = GBuffer[Float32](size)
  ),
  dispatch = (_, size) => StaticDispatch(((size + 255) / 256, 1, 1)),
  workgroupSize = (256, 1, 1),
): layout =>
  val idx = GIO.invocationId
  GIO.when(idx < 256):
    val value = GIO.read(layout.input, idx)
    GIO.write(layout.output, idx, value * 2.0f)

case class SumParams(value: Float32) extends GStruct[SumParams]
case class SumLayout(
  input: GBuffer[Float32], 
  output: GBuffer[Float32], 
  params: GUniform[SumParams]
) derives Layout

val sumProgram: GProgram[Int, SumLayout] = GProgram[Int, SumLayout](
  layout = size => SumLayout(
    input = GBuffer[Float32](size), 
    output = GBuffer[Float32](size), 
    params = GUniform[SumParams]()
  ),
  dispatch = (_, size) => StaticDispatch(((size + 255) / 256, 1, 1)),
  workgroupSize = (256, 1, 1),
): layout =>
  val idx = GIO.invocationId
  GIO.when(idx < 256):
    val value = GIO.read(layout.input, idx)
    val addValue = layout.params.read.value
    GIO.write(layout.output, idx, value + addValue)
```

## Компоновка программ с addProgram

Ключ к построению конвейеров — метод `addProgram`. Он принимает:

1. Программу для добавления в выполнение
2. Функцию для отображения параметров конвейера в параметры программы
3. Функцию для отображения раскладки конвейера в раскладку программы

```dotty
// Шаг 2: определим объединённую раскладку конвейера
case class PipelineLayout(
  input: GBuffer[Float32],
  doubled: GBuffer[Float32],   // Промежуточный буфер
  output: GBuffer[Float32],
  sumParams: GUniform[SumParams]
) derives Layout

// Шаг 3: скомпонуем конвейер
val doubleAndAddPipeline: GExecution[Int, PipelineLayout, PipelineLayout] =
  GExecution[Int, PipelineLayout]()
    .addProgram(doubleProgram)(
      size => size,  // Отображение параметров: размер конвейера -> размер программы
      layout => DoubleLayout(layout.input, layout.doubled)  // Отображение раскладки
    )
    .addProgram(sumProgram)(
      size => size,
      layout => SumLayout(layout.doubled, layout.output, layout.sumParams)
    )
```

Обратите внимание, как буфер `doubled` связывает две программы — первая пишет в него, а вторая читает из него.

> Конвейеры могут состоять из любого числа `GProgram`, образующих направленный ациклический граф.

## Запуск конвейера

Выполните конвейер с помощью `GBufferRegion`:

```dotty
@main
def runDoubleAndSumPipeline(): Unit = VkCyfraRuntime.using:
  val size = 256
  val inputData = (0 until size).map(_.toFloat).toArray
  val results = Array.ofDim[Float](size)

  val region = GBufferRegion
    .allocate[PipelineLayout]
    .map: layout =>
      doubleAndAddPipeline.execute(size, layout)

  region.runUnsafe(
    init = PipelineLayout(
      input = GBuffer(inputData),
      doubled = GBuffer[Float32](size),
      output = GBuffer[Float32](size),
      sumParams = GUniform(SumParams(10.0f)),
    ),
    onDone = layout => layout.output.readArray(results),
  )
```

## Операции GExecution

`GExecution` предоставляет несколько методов композиции:

### addProgram

Добавить ещё одну программу в конвейер, отобразив параметры и раскладку:

```dotty
execution.addProgram(program)(
  mapParams = pipelineParams => programParams,
  mapLayout = pipelineLayout => programLayout
)
```

### map

Преобразовать результирующую раскладку:

```dotty
execution.map(resultLayout => newResultLayout)
```

### flatMap

Последовательно выполнять `execution`, где вторая зависит от результата первой:

```dotty
execution.flatMap: resultLayout =>
  anotherExecution
```

## Пример: кейс фильтрации на fs2

Отличное чтение для понимания конвейеров — отчёт нашего контрибьютора `spamegg`. 
В нём описывается процесс реализации подхода к фильтрации на основе 
[параллельной префиксной суммы](https://developer.nvidia.com/gpugems/gpugems3/part-vi-gpu-computing/chapter-39-parallel-prefix-sum-scan-cuda). 
Настоятельно рекомендуется ознакомиться: [GSoC 2025: фильтрация fs2 через Cyfra](https://spamegg1.github.io/gsoc-2025/#fs2-filtering-through-cyfra).

Эта статья также затрагивает тему адаптации `GProgram` с несовпадающими раскладками и параметрами с помощью `contramap` и `contramapParams`. 
Они позволяют объединять любые несвязанные `GProgram` в один конвейер.

## Пример: симуляция жидкости Навье-Стокса

Модуль `cyfra-fluids` реализует полноценный трёхмерный решатель жидкости Навье-Стокса с использованием конвейеров `GExecution`. 
Каждый шаг симуляции объединяет несколько GPU-программ: силы, адвекцию, диффузию, проекцию давления и граничные условия. 
Конвейер `GPipeline` в этом примере построен из более чем 100 `GProgram`.

![Симуляция жидкости](../images/full_fluid_8s.gif)

[Посмотреть реализацию](https://github.com/ComputeNode/cyfra/tree/cab6b4cae3a3402a3de43272bc7cb50acf5ec67b/cyfra-fluids/src/main/scala/io/computenode/cyfra/fluids)

---

**Ссылки:**

- [Cyfra][cyfra]
- [GitHub](https://github.com/computenode/cyfra)

[cyfra]: https://cyfra.computenode.io/
