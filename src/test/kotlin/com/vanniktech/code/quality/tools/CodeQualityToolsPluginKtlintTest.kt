package com.vanniktech.code.quality.tools

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CodeQualityToolsPluginKtlintTest {
  @get:Rule val testProjectDir = TemporaryFolder()

  @Test fun success() {
    Roboter(testProjectDir)
      .withKotlinFile("src/main/kotlin/com/vanniktech/test/Foo.kt", "fun foo(param: Int) = param * param\n")
      .succeeds()
  }

  @Test fun configuration() {
    Roboter(testProjectDir)
      .withConfiguration(
        """
            |[*.{kt,kts}]
            |insert_final_newline=true
        """.trimMargin(),
      )
      .withKotlinFile("src/main/kotlin/com/vanniktech/test/Foo.kt", "fun foo(param: Int) = param * param")
      .fails(containsMessage = "/src/main/kotlin/com/vanniktech/test/Foo.kt:1:35: File must end with a newline (\\n) (standard:final-newline)")
  }

  @Test fun autoFormat() {
    Roboter(testProjectDir)
      .withConfiguration(
        """
            |[*.{kt,kts}]
            |insert_final_newline=true
        """.trimMargin(),
      )
      .withKotlinFile("src/main/kotlin/com/vanniktech/test/Foo.kt", "fun foo(param: Int) = param * param")
      .succeeds(taskToRun = "ktlintFormat")
      .hasKotlinFile("src/main/kotlin/com/vanniktech/test/Foo.kt", "fun foo(param: Int) = param * param\n")
  }

  @Test fun noSrcFolder() {
    Roboter(testProjectDir)
      .succeeds()
  }

  @Test fun fails() {
    Roboter(testProjectDir)
      .withKotlinFile("src/main/kotlin/com/vanniktech/test/Foo.kt", "fun foo( ) = Unit")
      .fails(containsMessage = "src/main/kotlin/com/vanniktech/test/Foo.kt:1:9: Unexpected spacing after \"(\"")
  }

  @Test fun experimental() {
    Roboter(testProjectDir)
      .withConfiguration(
        """
        |ktlint_experimental = enabled
        """.trimMargin(),
      )
      .withKotlinFile("src/main/kotlin/com/vanniktech/test/Foo.kt", "fun foo() =\n   Unit")
      .fails(containsMessage = "src/main/kotlin/com/vanniktech/test/Foo.kt:2:1: Unexpected indentation (3) (should be 4)")
  }

  @Test fun ignoresFileInBuildDirectory() {
    Roboter(testProjectDir)
      .withKotlinFile("build/Foo.kt", "fun foo( ) = Unit")
      .succeeds()
  }

  @Test fun failsOnKotlinScript() {
    Roboter(testProjectDir)
      .withKotlinFile("build.gradle.kts", "fun foo( ) = Unit")
      .fails(containsMessage = "build.gradle.kts:1:9: Unexpected spacing after \"(\"")
  }

  @Test fun autoCorrectKotlinScript() {
    Roboter(testProjectDir)
      .withKotlinFile("script.kts", "fun foo(param : Int) = param * param\n")
      .succeeds(taskToRun = "ktlintFormat")
      .hasKotlinFile("script.kts", "fun foo(param: Int) = param * param\n")
  }

  @Test fun version2() {
    Roboter(testProjectDir, version = "2.0.0")
      .withKotlinFile("script.kts", "fun foo(param : Int) = param * param\n")
      .succeeds(taskToRun = "ktlintFormat")
      .hasKotlinFile("script.kts", "fun foo(param: Int) = param * param\n")
  }

  @Test fun disabled() {
    Roboter(testProjectDir, enabled = false)
      .withKotlinFile("src/main/kotlin/com/vanniktech/test/Foo.kt", "fun foo( ) = Unit")
      .doesNothing()
  }

  @Test fun checkTaskRunsKtlint() {
    Roboter(testProjectDir)
      .withKotlinFile("src/main/kotlin/com/vanniktech/test/Foo.kt", "fun foo( ) = Unit")
      .fails(taskToRun = "check", taskToCheck = "ktlint", containsMessage = "src/main/kotlin/com/vanniktech/test/Foo.kt:1:9: Unexpected spacing after \"(\"")
  }

  class Roboter(
    private val directory: TemporaryFolder,
    enabled: Boolean = true,
    version: String = "1.8.0",
  ) {
    init {
      directory.newFile("build.gradle").writeText(
        """
          |plugins {
          |  id "kotlin"
          |  id "com.vanniktech.code.quality.tools"
          |}
          |
          |codeQualityTools {
          |  ktlint {
          |    enabled = $enabled
          |    toolVersion = "$version"
          |  }
          |  checkstyle.enabled = false
          |  pmd.enabled = false
          |  cpd.enabled = false
          |}
          |
          |repositories {
          |  mavenCentral()
          |}
          |
          |dependencies {
          |  implementation 'org.jetbrains.kotlin:kotlin-stdlib:2.5.0'
          |}
          |
        """.trimMargin(),
      )
    }

    fun withConfiguration(configuration: String) = write(".editorconfig", configuration)

    fun withKotlinFile(path: String, content: String) = write(path, content)

    fun hasKotlinFile(path: String, content: String) {
      assertEquals(content, File(directory.root, path).readText())
    }

    private fun write(path: String, content: String) = apply {
      val paths = path.split("/").dropLast(1).toTypedArray()
      if (paths.isNotEmpty()) directory.newFolder(*paths)
      directory.newFile(path).writeText(content)
    }

    fun succeeds(taskToRun: String = "ktlint") = apply {
      assertEquals(TaskOutcome.SUCCESS, run(taskToRun).build().task(":$taskToRun")?.outcome)
      assertReportsExist()
    }

    fun fails(taskToRun: String = "ktlint", taskToCheck: String = taskToRun, containsMessage: String) = apply {
      val buildResult = run(taskToRun).buildAndFail()
      assertEquals(TaskOutcome.FAILED, buildResult.task(":$taskToCheck")?.outcome)
      assertEquals(buildResult.output, true, buildResult.output.contains(containsMessage))
      assertReportsExist()
    }

    private fun assertReportsExist() {
      assertEquals(true, File(directory.root, "build/reports/ktlint/ktlint-checkstyle-report.xml").exists())
    }

    fun doesNothing(taskToRun: String = "ktlint") = apply {
      assertEquals(null, run(taskToRun).buildAndFail().task(":$taskToRun"))
    }

    private fun run(taskToRun: String) = GradleRunner.create()
      .withPluginClasspath()
      .withProjectDir(directory.root)
      .withArguments(taskToRun, "--info", "--stacktrace")
      .forwardOutput()
  }
}
