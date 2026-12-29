# Cyfra — библиотека GPU-вычислений

[Cyfra][cyfra] — это библиотека GPU-вычислений на чистом Scala 3. 
Она позволяет писать код, который выполняется на тысячах ядер GPU, сохраняя выразительность и типобезопасность Scala.

GPU-программирование с выразительностью Scala:

- **Чистый DSL на Scala 3**: Пишите GPU-код, используя привычный синтаксис Scala. Case class превращаются в GPU-структуры, функции компилируются в шейдеры.
- **Бэкенд Vulkan**: Прямое выполнение на GPU, совместимых с Vulkan. NVIDIA, AMD, Intel и Apple через MoltenVK.
- **Композируемые конвейеры**: Объединяйте GPU-программы в цепочки. Промежуточные данные остаются на GPU. Никаких передач на ЦП.
- **Типобезопасность**: Система типов Scala обнаруживает ошибки GPU-программирования на этапе компиляции.
- **Кроссплатформенность**: Linux, Windows, macOS. Напишите один раз — запускайте на любом оборудовании, поддерживающем Vulkan.
- **Нулевые накладные расходы**: Прямая компиляция в SPIR-V. Ваш код на Scala выполняется на нативных скоростях GPU.

## Реальные проекты, построенные на Cyfra

### GPU-сцены с трассировкой лучей

![Анимированная трассировка лучей](https://github.com/user-attachments/assets/3eac9f7f-72df-4a5d-b768-9117d651c78d)

GPU-ускоряемый трассировщик путей с поддержкой отражений, преломлений и мягких теней. 
Библиотека Foton предоставляет API для определения материалов, геометрических фигур и анимации движения камеры.

**Возможности:**

- Физически корректные материалы (диффузные, зеркальные, преломляющие)
- Примитивы «сфера», «плоскость», «куб» и «четырёхугольник»
- Мягкие тени и глобальное освещение
- Поддержка анимации с плавной интерполяцией

**Ссылки**:

- [Посмотреть код](https://github.com/ComputeNode/cyfra/blob/8ef5d789db33ace6e6bdf2d0d3063fc28d78fd41/cyfra-examples/src/main/scala/io/computenode/cyfra/samples/foton/AnimatedRaytrace.scala)
- [Смотреть доклад](https://www.youtube.com/watch?v=Prkp2VUVrYo)

### Решатель Навье-Стокса

![Симуляция жидкости](images/full_fluid_8s.gif)

Трёхмерный решатель несжимаемой жидкости Навье-Стокса, работающий полностью на GPU. 
Использует конвейеры `GExecution` для объединения нескольких стадий решателя: сил, адвекции, диффузии, проекции давления и граничных условий.

**Возможности:**

- Трёхмерные поля скорости, давления, плотности и температуры
- Силы плавучести и ограничение завихрённости
- Решатель давления на основе итераций Якоби
- Визуализация объёмным шагом по лучам
- Состояние с двойной буферизацией для устойчивой адвекции

**Ссылки**:

- [Посмотреть код](https://github.com/ComputeNode/cyfra/tree/8ef5d789db33ace6e6bdf2d0d3063fc28d78fd41/cyfra-fluids)

### Веб-приложение аналитики клиентов

![Кластеризация](images/clustering.gif)

Сервис сегментации клиентов в реальном времени с использованием GPU-ускоренной нечёткой кластеризации C-means. 
Демонстрирует, как создавать веб-приложения с Cyfra, включая HTTP-эндпоинты и потоковую обработку данных.

**Возможности:**

- Интеграция с потоками fs2
- GPU-ускоренный алгоритм кластеризации FCM
- REST API для сегментации в реальном времени
- Извлечение признаков из профилей клиентов
- Анимированная визуализация принадлежности к кластерам

**Ссылки**:

- [Посмотреть код](https://github.com/ComputeNode/cyfra/tree/main/cyfra-analytics)

### Анимированное множество Жюлиа

![Анимированное множество Жюлиа](https://raw.githubusercontent.com/ComputeNode/cyfra/main/assets/julia.gif)

Анимация фрактала «множество Жюлиа» с плавно изменяющимися параметрами. 
Демонстрирует способность библиотеки анимации Foton анимировать математические функции.

**Возможности:**

- Итерации фрактала на основе `GSeq`
- Плавная интерполяция параметров
- Настраиваемая цветовая карта

**Ссылки**:

- [Посмотреть пример](https://github.com/ComputeNode/cyfra/blob/main/cyfra-examples/src/main/scala/io/computenode/cyfra/samples/foton/AnimatedJulia.scala)

## Начало работы

> Cyfra требует наличия Vulkan на системе. Большинство современных GPU от NVIDIA, AMD и Intel работают из коробки. 
> Также понадобится JDK 21 или новее.

### Установка

Добавьте Cyfra в ваш `build.sbt` или другой сборочный инструмент:

```dotty
libraryDependencies ++= Seq(
  "io.computenode" %% "cyfra-foton" % "0.1.0-RC1" 
)
```

> В macOS нужно явно указать 2 дополнительные зависимости:
> 
> ```dotty
> libraryDependencies ++= Seq(
>   "io.computenode" %% "cyfra-foton" % "0.1.0-RC1",
>   "org.lwjgl" % "lwjgl" % "3.4.0" classifier "natives-macos-arm64",
>   "org.lwjgl" % "lwjgl-vulkan" % "3.4.0" classifier "natives-macos-arm64",
>   "org.lwjgl" % "lwjgl-vma" % "3.4.0" classifier "natives-macos-arm64",
> )
> ```

### Scala-CLI — GPU-скриптинг

Создайте новый scala-файл и вставьте:

```dotty
//> using scala "3.6.4"
//> using dep "io.computenode::cyfra-foton:0.1.0-RC1"
```

Затем напишите свой код на Cyfra! Пример:

```dotty
//> using scala "3.6.4"
//> using dep "io.computenode::cyfra-foton:0.1.0-RC1"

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

Затем можно запустить его командой:

```
scala filename.scala
```

> Необходимые зависимости для MacOS. В macOS нужно явно указать 3 дополнительные зависимости:
> 
> ```dotty
> //> using scala "3.6.4"
> //> using dep "io.computenode::cyfra-foton:0.1.0-RC1"
> //> using dep "org.lwjgl:lwjgl:3.4.0,classifier=natives-macos-arm64"
> //> using dep "org.lwjgl:lwjgl-vulkan:3.4.0,classifier=natives-macos-arm64"
> //> using dep "org.lwjgl:lwjgl-vma:3.4.0,classifier=natives-macos-arm64"
> ...
> ```


---

**Ссылки:**

- [Cyfra][cyfra]
- [GitHub](https://github.com/computenode/cyfra)

[cyfra]: https://cyfra.computenode.io/
