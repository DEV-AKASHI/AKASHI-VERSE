import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.dependencies

/** Hilt + KSP para módulos que declaran o consumen inyección de dependencias. */
class AndroidHiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            apply(plugin = "com.google.devtools.ksp")
            apply(plugin = "com.google.dagger.hilt.android")

            val compiler = libs.findLibrary("hilt.compiler").get()

            dependencies {
                add("implementation", libs.findLibrary("hilt.android").get())
                add("ksp", compiler)
                add("kspTest", compiler)
                add("testImplementation", libs.findLibrary("hilt.android.testing").get())
            }
        }
    }
}
