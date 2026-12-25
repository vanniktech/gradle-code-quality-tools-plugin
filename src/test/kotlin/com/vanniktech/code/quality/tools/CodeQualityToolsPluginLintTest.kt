package com.vanniktech.code.quality.tools

import com.android.build.gradle.LintPlugin
import org.gradle.api.Project
import org.junit.Assert.assertEquals
import org.junit.Test

class CodeQualityToolsPluginLintTest : CommonCodeQualityToolsTest() {
  @Test fun empty() {
    emptyProjects.forEach { project ->
      assertEquals(false, project.addLint(defaultExtensions()))
    }
  }

  @Test fun java() {
    javaProjects.forEach { project ->
      assertEquals(true, project.addLint(defaultExtensions()))
    }
  }

  @Test fun javaLintAlreadyApplied() {
    javaProjects.forEach { project ->
      project.plugins.apply(LintPlugin::class.java)
      assertEquals(true, project.addLint(defaultExtensions()))
    }
  }

  @Test fun kotlin() {
    kotlinProjects.forEach { project ->
      assertEquals(false, project.addLint(defaultExtensions()))
    }
  }

  @Test fun android() {
    androidProjects.forEach { project ->
      assertEquals(true, project.addLint(defaultExtensions()))

      assertLint(project)
    }
  }

  private fun assertLint(project: Project) {
    assertEquals(true, project.lintOptions.warningsAsErrors)
    assertEquals(true, project.lintOptions.abortOnError)
    assertEquals(true, project.lintOptions.printTextReport)
    assertEquals(false, project.lintOptions.checkAllWarnings)
    assertEquals(null, project.lintOptions.baseline)

    assertEquals(true, taskDependsOn(project.check, "lint"))
  }

  @Test fun configurations() {
    val extension = defaultExtensions()
    extension.lint.textReport = null
    extension.lint.textOutput = "stdout"

    extension.lint.abortOnError = false
    extension.lint.warningsAsErrors = false
    extension.lint.checkAllWarnings = true

    extension.lint.baselineFileName = "baseline.xml"

    assertEquals(true, androidAppProject.addLint(extension))
    assertEquals(false, androidAppProject.lintOptions.warningsAsErrors)
    assertEquals(false, androidAppProject.lintOptions.abortOnError)
    assertEquals(true, androidAppProject.lintOptions.checkAllWarnings)
    assertEquals(false, androidAppProject.lintOptions.printTextReport)
    assertEquals(true, androidAppProject.lintOptions.absolutePaths)
    assertEquals(null, androidAppProject.lintOptions.lintConfig)
    assertEquals(false, androidAppProject.lintOptions.checkReleaseBuilds)
    assertEquals(true, androidAppProject.lintOptions.checkTestSources)
    assertEquals(false, androidAppProject.lintOptions.checkDependencies)
    assertEquals(androidAppProject.file("baseline.xml"), androidAppProject.lintOptions.baseline)

    assertEquals(true, androidLibraryProject.addLint(extension))
    assertEquals(false, androidLibraryProject.lintOptions.warningsAsErrors)
    assertEquals(false, androidLibraryProject.lintOptions.abortOnError)
    assertEquals(true, androidLibraryProject.lintOptions.checkAllWarnings)
    assertEquals(false, androidLibraryProject.lintOptions.printTextReport)
    assertEquals(true, androidLibraryProject.lintOptions.absolutePaths)
    assertEquals(null, androidLibraryProject.lintOptions.lintConfig)
    assertEquals(false, androidLibraryProject.lintOptions.checkReleaseBuilds)
    assertEquals(true, androidLibraryProject.lintOptions.checkTestSources)
    assertEquals(false, androidLibraryProject.lintOptions.checkDependencies)
    assertEquals(androidLibraryProject.file("baseline.xml"), androidLibraryProject.lintOptions.baseline)
  }

  @Test fun configurationsWhenNotFailEarly() {
    val extension = defaultExtensions()
    extension.failEarly = false

    extension.lint.abortOnError = true
    extension.lint.warningsAsErrors = true

    assertEquals(true, androidAppProject.addLint(extension))
    assertEquals(true, androidAppProject.lintOptions.abortOnError)
    assertEquals(true, androidAppProject.lintOptions.warningsAsErrors)

    assertEquals(true, androidLibraryProject.addLint(extension))
    assertEquals(true, androidLibraryProject.lintOptions.abortOnError)
    assertEquals(true, androidLibraryProject.lintOptions.warningsAsErrors)
  }

  @Test fun checkAllWarnings() {
    val extension = defaultExtensions()
    extension.failEarly = false

    extension.lint.checkAllWarnings = true

    assertEquals(true, androidAppProject.addLint(extension))
    assertEquals(true, androidAppProject.lintOptions.checkAllWarnings)

    assertEquals(true, androidLibraryProject.addLint(extension))
    assertEquals(true, androidLibraryProject.lintOptions.checkAllWarnings)
  }

  @Test fun absolutePaths() {
    val extension = defaultExtensions()
    extension.lint.absolutePaths = false

    assertEquals(true, androidAppProject.addLint(extension))
    assertEquals(false, androidAppProject.lintOptions.absolutePaths)

    assertEquals(true, androidLibraryProject.addLint(extension))
    assertEquals(false, androidLibraryProject.lintOptions.absolutePaths)
  }

  @Test fun checkReleaseBuilds() {
    val extension = defaultExtensions()
    extension.lint.checkReleaseBuilds = true

    assertEquals(true, androidAppProject.addLint(extension))
    assertEquals(true, androidAppProject.lintOptions.checkReleaseBuilds)

    assertEquals(true, androidLibraryProject.addLint(extension))
    assertEquals(true, androidLibraryProject.lintOptions.checkReleaseBuilds)
  }

  @Test fun checkTestSources() {
    val extension = defaultExtensions()
    extension.lint.checkTestSources = false

    assertEquals(true, androidAppProject.addLint(extension))
    assertEquals(false, androidAppProject.lintOptions.checkTestSources)

    assertEquals(true, androidLibraryProject.addLint(extension))
    assertEquals(false, androidLibraryProject.lintOptions.checkTestSources)
  }

  @Test fun checkDependencies() {
    val extension = defaultExtensions()
    extension.lint.checkDependencies = true

    assertEquals(true, androidAppProject.addLint(extension))
    assertEquals(true, androidAppProject.lintOptions.checkDependencies)

    assertEquals(true, androidLibraryProject.addLint(extension))
    assertEquals(true, androidLibraryProject.lintOptions.checkDependencies)
  }

  @Test fun lintConfigFile() {
    val extension = defaultExtensions()

    extension.lint.lintConfig = androidAppProject.file("lint.xml")
    assertEquals(true, androidAppProject.addLint(extension))
    assertEquals(extension.lint.lintConfig, androidAppProject.lintOptions.lintConfig)

    extension.lint.lintConfig = androidLibraryProject.file("lint.xml")
    assertEquals(true, androidLibraryProject.addLint(extension))
    assertEquals(extension.lint.lintConfig, androidLibraryProject.lintOptions.lintConfig)
  }

  @Test fun failEarlyFalse() {
    val extension = defaultExtensions()
    extension.failEarly = false

    assertEquals(true, androidLibraryProject.addLint(extension))
    assertEquals(false, androidLibraryProject.lintOptions.warningsAsErrors)
    assertEquals(false, androidLibraryProject.lintOptions.abortOnError)
  }

  @Test fun enabled() {
    val extension = defaultExtensions()
    extension.lint.enabled = false

    for (project in projects) {
      assertEquals(false, project.addLint(extension))
    }
  }
}
