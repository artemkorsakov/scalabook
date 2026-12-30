import sbt.*

// @formatter:off
object Dependencies {
  val Scala = "3.10.1"

  object cats {
    private val version       = "2.13.0"

    val algebra   = "org.typelevel" %% "algebra"        % version
    val alleycats = "org.typelevel" %% "alleycats-core" % version
    val core      = "org.typelevel" %% "cats-core"      % version
    val free      = "org.typelevel" %% "cats-free"      % version
    val kernel    = "org.typelevel" %% "cats-kernel"    % version
    val laws      = "org.typelevel" %% "cats-laws"      % version
    val testkit   = "org.typelevel" %% "cats-testkit"   % version
  }

  object catsEffect {
    private val version = "3.7.1"

    val core   = "org.typelevel" %% "cats-effect"        % version
    val kernel = "org.typelevel" %% "cats-effect-kernel" % version
    val std    = "org.typelevel" %% "cats-effect-std"    % version
  }
  
  object cyfra {
    private val version = "0.1.0-RC1"
    private val lwjglVersion = "3.4.3"

    val core        = "io.computenode" %% "cyfra-core"      % version
    val foton       = "io.computenode" %% "cyfra-foton"      % version
    val fs2interop  = "io.computenode" %% "cyfra-fs2interop" % version
    val lwjgl       = "org.lwjgl"      % "lwjgl"             % lwjglVersion classifier "natives-macos-arm64"
    val lwjglVma    = "org.lwjgl"      % "lwjgl-vma"         % lwjglVersion classifier "natives-macos-arm64"
    val lwjglVulkan = "org.lwjgl"      % "lwjgl-vulkan"      % lwjglVersion classifier "natives-macos-arm64"
  }

  object fs2 {
    private val version = "3.16.0"

    val core     = "co.fs2" %% "fs2-core"             % version
    val io       = "co.fs2" %% "fs2-io"               % version
    val reactive = "co.fs2" %% "fs2-reactive-streams" % version
    val scodec   = "co.fs2" %% "fs2-scodec"           % version
  }

  object http4s {
    private val version = "0.23.39"

    val emberServer = "org.http4s" %% "http4s-ember-server" % version
    val server      = "org.http4s" %% "http4s-server"       % version
  }

  object iron {
    private val version = "3.4.1"

    val cats       = "io.github.iltotore" %% "iron-cats"       % version
    val core       = "io.github.iltotore" %% "iron"            % version
    val scalacheck = "io.github.iltotore" %% "iron-scalacheck" % version
  }

  object laika {
    private val version = "1.3.2"

    val core    = "org.typelevel" %% "laika-core"    % version
    val io      = "org.typelevel" %% "laika-io"      % version
    val preview = "org.typelevel" %% "laika-preview" % version
    val pdf     = "org.typelevel" %% "laika-pdf"     % version
  }

  object log4cats {
    private val version = "2.8.0"

    val core  = "org.typelevel" %% "log4cats-core"  % version
    val noop  = "org.typelevel" %% "log4cats-noop"  % version
    val slf4j = "org.typelevel" %% "log4cats-slf4j" % version
  }

  object reactify {
    val reactify = "com.outr" %% "reactify" % "4.2.0"
  }

  object sttp {
    private val tapirVersion = "1.14.5"
    
    val client            = "com.softwaremill.sttp.client4" %% "core"                    % "4.2.0"
    val model             = "com.softwaremill.sttp.model"   %% "core"                    % "1.9.2"
    val tapirHttp4sServer = "com.softwaremill.sttp.tapir"   %% "tapir-http4s-server"     % tapirVersion
    val tapirJson         = "com.softwaremill.sttp.tapir"   %% "tapir-json-circe"        % tapirVersion
    val tapirSwagger      = "com.softwaremill.sttp.tapir"   %% "tapir-swagger-ui-bundle" % tapirVersion
  }

  object weaver {
    private val version = "0.8.4"

    val cats       = "com.disneystreaming" %% "weaver-cats"       % version
    val discipline = "com.disneystreaming" %% "weaver-discipline" % version
    val scalacheck = "com.disneystreaming" %% "weaver-scalacheck" % version
  }

  val exampleLibs: Seq[ModuleID] =
    Seq(
      cats.core,
      cats.kernel,
      catsEffect.core,
      catsEffect.kernel,
      catsEffect.std,
      cyfra.core,
      cyfra.foton,
      cyfra.fs2interop,
      cyfra.lwjgl,
      cyfra.lwjglVma,
      cyfra.lwjglVulkan,
      fs2.core,
      fs2.io,
      fs2.reactive,
      fs2.scodec,
      http4s.emberServer,
      log4cats.core,
      log4cats.slf4j,
      reactify.reactify,
      sttp.tapirHttp4sServer,
      sttp.tapirJson,
      sttp.tapirSwagger
    )

  val exampleTestLibs: Seq[ModuleID] =
    Seq(
      cats.laws,
      cats.testkit,
      catsEffect.kernel,
      iron.cats,
      iron.scalacheck,
      weaver.cats,
      weaver.discipline,
      weaver.scalacheck
    ).map(_ % Test)

  val siteLibs: Seq[ModuleID] =
    Seq(
      cats.core,
      catsEffect.core,
      catsEffect.kernel,
      http4s.server,
      laika.core,
      laika.io,
      laika.pdf,
      laika.preview,
      sttp.client,
      sttp.model,
    )
}
// @formatter:on