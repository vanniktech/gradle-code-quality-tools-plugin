package com.vanniktech.code.quality.tools

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.Lint
import com.android.build.api.dsl.TestExtension
import com.android.build.gradle.LintPlugin
import de.aaschmid.gradle.plugins.cpd.Cpd
import de.aaschmid.gradle.plugins.cpd.CpdExtension
import de.aaschmid.gradle.plugins.cpd.CpdPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.attributes.Usage
import org.gradle.api.plugins.quality.Checkstyle
import org.gradle.api.plugins.quality.CheckstyleExtension
import org.gradle.api.plugins.quality.CheckstylePlugin
import org.gradle.api.plugins.quality.Pmd
import org.gradle.api.plugins.quality.PmdExtension
import org.gradle.api.plugins.quality.PmdPlugin
import org.gradle.language.base.plugins.LifecycleBasePlugin.CHECK_TASK_NAME
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.lang.module.ModuleDescriptor.Version

const val GROUP_VERIFICATION = "verification"

class CodeQualityToolsPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    val extension = target.extensions.create("codeQualityTools", CodeQualityToolsPluginExtension::class.java, target.objects)

    val hasSubProjects = target.subprojects.size > 0

    if (hasSubProjects) {
      target.subprojects { subProject ->
        subProject.afterEvaluate {
          addCodeQualityTools(it, target, extension)
        }
      }
    } else {
      target.afterEvaluate {
        addCodeQualityTools(it, target, extension)
      }
    }
  }

  private fun addCodeQualityTools(project: Project, rootProject: Project, extension: CodeQualityToolsPluginExtension) {
    project.addPmd(rootProject, extension)
    project.addCheckstyle(rootProject, extension)
    project.addKtlint(rootProject, extension)
    project.addKotlin(extension)
    project.addCpd(extension)
    project.addLint(extension)
  }
}

private fun hasLintPluginOnClassPath(): Boolean = try {
  Class.forName("com.android.build.gradle.LintPlugin")
  true
} catch (_: ClassNotFoundException) {
  false
}

fun Project.kotlinFiles(baseDir: String? = null) = fileTree(baseDir ?: projectDir)
  .setIncludes(listOf("**/*.kt", "**/*.kts"))
  .setExcludes(
    listOf(
      "build/",
      "generated/",
      "src/test/snapshots/", // Paparazzi.
    ),
  )

fun Project.editorconfigFile() = fileTree(mapOf("dir" to ".", "include" to ".editorconfig"))

fun Project.addPmd(rootProject: Project, extension: CodeQualityToolsPluginExtension): Boolean {
  val isNotIgnored = !shouldIgnore(extension)
  val isEnabled = extension.pmd.enabled
  val isPmdSupported = isJavaProject() || isAndroidProject()

  if (isNotIgnored && isEnabled && isPmdSupported) {
    plugins.apply(PmdPlugin::class.java)

    extensions.configure(PmdExtension::class.java) {
      it.toolVersion = extension.pmd.toolVersion
      it.isIgnoreFailures = extension.pmd.ignoreFailures ?: !extension.failEarly
      it.ruleSetFiles = files(rootProject.file(extension.pmd.ruleSetFile))
    }

    tasks.register("pmd", Pmd::class.java) {
      it.description = "Runs pmd."
      it.group = GROUP_VERIFICATION

      it.ruleSets = emptyList()

      it.source = fileTree(extension.pmd.source)
      it.include(extension.pmd.include)
      it.exclude(extension.pmd.exclude)

      it.reports.html.required.set(extension.htmlReports)
      it.reports.xml.required.set(extension.xmlReports)
    }

    tasks.named(CHECK_TASK_NAME).configure { it.dependsOn("pmd") }
    return true
  }

  return false
}

fun Project.addCheckstyle(rootProject: Project, extension: CodeQualityToolsPluginExtension): Boolean {
  val isNotIgnored = !shouldIgnore(extension)
  val isEnabled = extension.checkstyle.enabled
  val isCheckstyleSupported = isJavaProject() || isAndroidProject()

  if (isNotIgnored && isEnabled && isCheckstyleSupported) {
    plugins.apply(CheckstylePlugin::class.java)

    extensions.configure(CheckstyleExtension::class.java) {
      it.toolVersion = extension.checkstyle.toolVersion
      it.configFile = rootProject.file(extension.checkstyle.configFile)
      it.isIgnoreFailures = extension.checkstyle.ignoreFailures ?: !extension.failEarly
      it.isShowViolations = extension.checkstyle.showViolations ?: extension.failEarly
    }

    tasks.register("checkstyle", Checkstyle::class.java) {
      it.description = "Runs checkstyle."
      it.group = GROUP_VERIFICATION

      it.source = fileTree(extension.checkstyle.source)
      it.include(extension.checkstyle.include)
      it.exclude(extension.checkstyle.exclude)

      it.classpath = files()

      it.reports.html.required.set(extension.htmlReports)
      it.reports.xml.required.set(extension.xmlReports)
    }

    tasks.named(CHECK_TASK_NAME).configure { it.dependsOn("checkstyle") }
    return true
  }

  return false
}

fun Project.addLint(extension: CodeQualityToolsPluginExtension): Boolean {
  val isNotIgnored = !shouldIgnore(extension)
  val isEnabled = extension.lint.enabled

  if (isNotIgnored && isEnabled) {
    val lintOptions = when {
      plugins.hasPlugin("com.android.lint") -> extensions.getByType(Lint::class.java)
      plugins.hasPlugin("com.android.application") -> extensions.getByType(ApplicationExtension::class.java).lint
      plugins.hasPlugin("com.android.library") -> extensions.getByType(LibraryExtension::class.java).lint
      plugins.hasPlugin("com.android.test") -> extensions.getByType(TestExtension::class.java).lint
      plugins.hasPlugin("com.android.kotlin.multiplatform.library") -> extensions.getByType(KotlinMultiplatformExtension::class.java).extensions.getByType(KotlinMultiplatformAndroidLibraryTarget::class.java).lint
      isJavaProject() && hasLintPluginOnClassPath() -> {
        plugins.apply(LintPlugin::class.java)
        extensions.getByType(Lint::class.java)
      }
      else -> {
        null
      }
    }

    if (lintOptions != null) {
      lintOptions.warningsAsErrors = extension.lint.warningsAsErrors ?: extension.failEarly
      lintOptions.abortOnError = extension.lint.abortOnError ?: extension.failEarly

      extension.lint.checkAllWarnings?.let {
        lintOptions.checkAllWarnings = it
      }

      extension.lint.absolutePaths?.let {
        lintOptions.absolutePaths = it
      }

      extension.lint.baselineFileName?.let {
        lintOptions.baseline = file(it)
      }

      extension.lint.lintConfig?.let {
        lintOptions.lintConfig = it
      }

      extension.lint.checkReleaseBuilds?.let {
        lintOptions.checkReleaseBuilds = it
      }

      extension.lint.checkTestSources?.let {
        lintOptions.checkTestSources = it
      }

      extension.lint.checkDependencies?.let {
        lintOptions.checkDependencies = it
      }

      extension.lint.textReport?.let {
        lintOptions.printTextReport = it
      }

      tasks.named(CHECK_TASK_NAME).configure { it.dependsOn("lint") }
      return true
    }
  }

  return false
}

fun Project.addKotlin(extension: CodeQualityToolsPluginExtension): Boolean {
  val isNotIgnored = !shouldIgnore(extension)
  val isKotlinProject = isKotlinProject()

  if (isNotIgnored && isKotlinProject) {
    project.tasks.withType(KotlinCompile::class.java) { kotlinCompile ->
      kotlinCompile.compilerOptions {
        allWarningsAsErrors.set(extension.kotlin.allWarningsAsErrors)
      }
    }
    return true
  }

  return false
}

fun Project.addKtlint(rootProject: Project, extension: CodeQualityToolsPluginExtension): Boolean {
  val isNotIgnored = !shouldIgnore(extension)
  val isEnabled = extension.ktlint.enabled
  val isKtlintSupported = isKotlinProject()

  if (isNotIgnored && isEnabled && isKtlintSupported) {
    val ktlint = "ktlint"

    val ktlintVersion = extension.ktlint.toolVersion
    val group = when {
      Version.parse(ktlintVersion) < Version.parse("2.0.0") -> "com.pinterest.ktlint"
      else -> "io.github.ktlint.core"
    }

    val mainClass = when {
      Version.parse(ktlintVersion) < Version.parse("2.0.0") -> "com.pinterest.ktlint.Main"
      else -> "io.github.ktlint.core.Main"
    }

    val ktlintConfiguration = configurations.create(ktlint) { configuration ->
      configuration.attributes {
        it.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.javaObjectType, Usage.JAVA_RUNTIME))
      }

      configuration.isCanBeConsumed = false

      configuration.defaultDependencies {
        it.add(dependencies.create("$group:ktlint-cli:$ktlintVersion"))
      }
    }

    tasks.register(ktlint, KtLintTask::class.java) { task ->
      task.version = extension.ktlint.toolVersion
      task.mainClass = mainClass
      task.classpath.from(ktlintConfiguration)
      task.outputDirectory = layout.buildDirectory.dir("reports/ktlint/")
      task.inputs.files(kotlinFiles(), rootProject.editorconfigFile())
    }

    tasks.register("ktlintFormat", KtLintFormatTask::class.java) { task ->
      task.version = extension.ktlint.toolVersion
      task.mainClass = mainClass
      task.classpath.from(ktlintConfiguration)
      task.outputDirectory = layout.buildDirectory.dir("reports/ktlint/")
      task.inputs.files(kotlinFiles(), rootProject.editorconfigFile())
    }

    tasks.named(CHECK_TASK_NAME).configure { it.dependsOn(ktlint) }
    return true
  }

  return false
}

fun Project.addCpd(extension: CodeQualityToolsPluginExtension): Boolean {
  val isNotIgnored = !shouldIgnore(extension)
  val isEnabled = extension.cpd.enabled
  val isCpdSupported = isJavaProject() || isAndroidProject()

  if (isNotIgnored && isEnabled && isCpdSupported) {
    plugins.apply(CpdPlugin::class.java)

    extensions.configure(CpdExtension::class.java) {
      it.language = extension.cpd.language
      it.toolVersion = extension.pmd.toolVersion
      it.isIgnoreFailures = extension.cpd.ignoreFailures ?: !extension.failEarly
      it.minimumTokenCount = extension.cpd.minimumTokenCount
    }

    // CPD Plugin already creates the task so we'll just reconfigure it.
    tasks.named("cpdCheck", Cpd::class.java) {
      it.description = "Runs cpd."
      it.group = GROUP_VERIFICATION

      it.reports.text.required.set(extension.textReports)
      it.reports.xml.required.set(extension.xmlReports)

      it.encoding = "UTF-8"
      it.source = fileTree(extension.cpd.source).filter { source ->
        source.name.endsWith(".${extension.cpd.language}")
      }.asFileTree
    }

    tasks.named(CHECK_TASK_NAME).configure { it.dependsOn("cpdCheck") }
    return true
  }

  return false
}

private fun Project.shouldIgnore(extension: CodeQualityToolsPluginExtension) = extension.ignoreProjects.contains(name)

private fun Project.isJavaProject(): Boolean {
  val isJava = plugins.hasPlugin("java")
  val isJavaLibrary = plugins.hasPlugin("java-library")
  val isJavaGradlePlugin = plugins.hasPlugin("java-gradle-plugin")
  return isJava || isJavaLibrary || isJavaGradlePlugin
}

private fun Project.isAndroidProject(): Boolean {
  val isAndroidLibrary = plugins.hasPlugin("com.android.library")
  val isAndroidApp = plugins.hasPlugin("com.android.application")
  val isAndroidTest = plugins.hasPlugin("com.android.test")
  val isAndroidInstantApp = plugins.hasPlugin("com.android.instantapp")
  return isAndroidLibrary || isAndroidApp || isAndroidTest || isAndroidInstantApp
}

private fun Project.isKotlinProject(): Boolean {
  val isKotlin = plugins.hasPlugin("kotlin")
  val isKotlinAndroid = plugins.hasPlugin("kotlin-android")
  val isKotlinMultiPlatform = plugins.hasPlugin("org.jetbrains.kotlin.multiplatform")
  val isKotlinPlatformCommon = plugins.hasPlugin("kotlin-platform-common")
  val isKotlinPlatformJvm = plugins.hasPlugin("kotlin-platform-jvm")
  val isKotlinPlatformJs = plugins.hasPlugin("kotlin-platform-js")
  return isKotlin || isKotlinAndroid || isKotlinMultiPlatform || isKotlinPlatformCommon || isKotlinPlatformJvm || isKotlinPlatformJs
}
