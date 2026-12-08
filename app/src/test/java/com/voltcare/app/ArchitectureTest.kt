package com.voltcare.app

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.properties.CanBeAnnotated
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import org.junit.Test
import java.io.File

/**
 * Pagar arsitektur VoltCare (ArchUnit, REPORT-ONLY). Tes ini TIDAK PERNAH gagal karena pelanggaran: hasilnya hanya ditulis ke
 * `build/reports/archunit/archunit-report.txt`, yang dibaca workflow `android-artifact.yml` (`ARCHUNIT_STATUS`, `RULES`, `VIOLATIONS`).
 * `ARCHUNIT_STATUS=OK` hanya bila kelas berhasil diimpor DAN setiap aturan punya subjek (tidak kosong); selain itu `INCOMPLETE`/`ERROR`
 * = `NOT VERIFIED` di laporan (alat gagal != lulus).
 *
 * Aturan merujuk batas yang tertulis di PROJECT_STATE.md (Batch 1.0.0): data layer murni, util tidak tahu UI/komponen Android
 * tingkat tinggi, layar Compose lewat ViewModel (bukan DAO langsung), entity/DAO hanya di paket yang dikover aturan keep R8
 * (`proguard-rules.pro`: `-keep class com.voltcare.app.data.db.entity.**`), serta larangan GlobalScope/AsyncTask (guard Threading).
 * Nama paket memakai awalan penuh `com.voltcare.app.` agar `..ui..` tidak ikut mencocokkan `androidx.compose.ui`.
 *
 * STATUS: NOT VERIFIED — belum pernah dijalankan (sandbox tanpa Gradle/Maven). Dependensi sumber diperiksa lewat peta import
 * (`grep`), bukan lewat bytecode; laporan CI pertama menentukan apakah semua aturan benar-benar lulus.
 */
class ArchitectureTest {

    private class Spec(
        val title: String,
        val rule: ArchRule,
        val subject: DescribedPredicate<in JavaClass>
    )

    @Test
    fun arsitekturVoltCareTerlaporkan() {
        val report = File("build/reports/archunit/archunit-report.txt")
        report.parentFile?.mkdirs()
        try {
            val imported = ClassFileImporter()
                .withImportOption(ImportOption.DoNotIncludeTests())
                .withImportOption { location -> !location.contains("UnitTest") }
                .importPackages(ROOT)

            val specs = buildSpecs()
            var violations = 0
            var incomplete = 0
            val body = StringBuilder()

            for (spec in specs) {
                val subjects = imported.that(spec.subject).size
                if (subjects == 0) {
                    incomplete++
                    body.appendLine("[EMPTY] ${spec.title} :: tak ada kelas subjek (tidak terverifikasi)")
                    continue
                }
                val result = spec.rule.evaluate(imported)
                if (result.hasViolation()) {
                    val details = result.failureReport.details
                    violations += maxOf(1, details.size)
                    body.appendLine("[FAIL] ${spec.title} :: ${details.size} pelanggaran ($subjects kelas subjek)")
                    details.take(MAX_DETAIL_PER_RULE).forEach { body.appendLine("  - ${it.take(MAX_LINE)}") }
                    if (details.size > MAX_DETAIL_PER_RULE) {
                        body.appendLine("  - ... ${details.size - MAX_DETAIL_PER_RULE} baris lain dipotong")
                    }
                } else {
                    body.appendLine("[PASS] ${spec.title} ($subjects kelas subjek)")
                }
            }

            val status = if (imported.size == 0 || incomplete > 0) "INCOMPLETE" else "OK"
            val head = buildString {
                appendLine("ARCHUNIT_STATUS=$status")
                appendLine("CLASSES=${imported.size}")
                appendLine("RULES=${specs.size}")
                appendLine("VIOLATIONS=$violations")
                if (imported.size == 0) appendLine("CATATAN=tak ada kelas $ROOT yang terimpor (cek classpath tes)")
                if (incomplete > 0) appendLine("CATATAN=$incomplete aturan tanpa kelas subjek")
            }
            report.writeText(head + body.toString())
        } catch (t: Throwable) {
            report.writeText("ARCHUNIT_STATUS=ERROR\nPESAN=${t.javaClass.name}: ${t.message}\n")
            throw t
        }
    }

    private fun buildSpecs(): List<Spec> = listOf(
        Spec(
            "data.. tidak bergantung ke ui, navigation, service, receiver",
            noClasses().that().resideInAPackage("$ROOT.data..")
                .should().dependOnClassesThat().resideInAnyPackage(
                    "$ROOT.ui..", "$ROOT.navigation..", "$ROOT.service..", "$ROOT.receiver.."
                )
                .because("lapisan data (Room) harus bisa dipakai service/receiver/UI tanpa siklus")
                .allowEmptyShould(true),
            JavaClass.Predicates.resideInAPackage("$ROOT.data..")
        ),
        Spec(
            "util.. tidak bergantung ke ui, navigation, service, receiver",
            noClasses().that().resideInAPackage("$ROOT.util..")
                .should().dependOnClassesThat().resideInAnyPackage(
                    "$ROOT.ui..", "$ROOT.navigation..", "$ROOT.service..", "$ROOT.receiver.."
                )
                .because("util = alat bersama; arah dependensi ke atas membuat siklus")
                .allowEmptyShould(true),
            JavaClass.Predicates.resideInAPackage("$ROOT.util..")
        ),
        Spec(
            "ui.. tidak bergantung ke service, receiver",
            noClasses().that().resideInAPackage("$ROOT.ui..")
                .should().dependOnClassesThat().resideInAnyPackage("$ROOT.service..", "$ROOT.receiver..")
                .because("UI membaca state lewat ViewModel/util; service dan receiver berdiri sendiri (alarm tetap jalan saat app di-kill)")
                .allowEmptyShould(true),
            JavaClass.Predicates.resideInAPackage("$ROOT.ui..")
        ),
        Spec(
            "service.. dan receiver.. tidak bergantung ke ui, navigation",
            noClasses().that().resideInAnyPackage("$ROOT.service..", "$ROOT.receiver..")
                .should().dependOnClassesThat().resideInAnyPackage("$ROOT.ui..", "$ROOT.navigation..")
                .because("jalur alarm/monitor harus tetap hidup tanpa lapisan Compose")
                .allowEmptyShould(true),
            JavaClass.Predicates.resideInAnyPackage("$ROOT.service..", "$ROOT.receiver..")
        ),
        Spec(
            "layar Compose (ui.screens.. *Screen*) tidak memakai DAO langsung",
            noClasses().that().resideInAPackage("$ROOT.ui.screens..").and().haveSimpleNameContaining("Screen")
                .should().dependOnClassesThat().resideInAPackage("$ROOT.data.db.dao..")
                .because("akses data lewat ViewModel")
                .allowEmptyShould(true),
            JavaClass.Predicates.resideInAPackage("$ROOT.ui.screens..").and(JavaClass.Predicates.simpleNameContaining("Screen"))
        ),
        Spec(
            "layar Compose (ui.screens.. *Screen*) tidak memakai AppDatabase langsung",
            noClasses().that().resideInAPackage("$ROOT.ui.screens..").and().haveSimpleNameContaining("Screen")
                .should().dependOnClassesThat().haveFullyQualifiedName("$ROOT.data.db.AppDatabase")
                .because("akses data lewat ViewModel")
                .allowEmptyShould(true),
            JavaClass.Predicates.resideInAPackage("$ROOT.ui.screens..").and(JavaClass.Predicates.simpleNameContaining("Screen"))
        ),
        Spec(
            "kelas @Entity hanya di data.db.entity..",
            classes().that().areAnnotatedWith("androidx.room.Entity")
                .should().resideInAPackage("$ROOT.data.db.entity..")
                .because("aturan keep R8 di proguard-rules.pro hanya mencakup paket entity")
                .allowEmptyShould(true),
            CanBeAnnotated.Predicates.annotatedWith("androidx.room.Entity")
        ),
        Spec(
            "kelas @Dao hanya di data.db.dao..",
            classes().that().areAnnotatedWith("androidx.room.Dao")
                .should().resideInAPackage("$ROOT.data.db.dao..")
                .because("satu lokasi DAO, mudah diaudit")
                .allowEmptyShould(true),
            CanBeAnnotated.Predicates.annotatedWith("androidx.room.Dao")
        ),
        Spec(
            "tidak memakai kotlinx.coroutines.GlobalScope",
            noClasses().should().dependOnClassesThat().haveFullyQualifiedName("kotlinx.coroutines.GlobalScope")
                .because("coroutine tanpa pemilik/lifecycle (guard Threading)")
                .allowEmptyShould(true),
            JavaClass.Predicates.resideInAPackage("$ROOT..")
        ),
        Spec(
            "tidak memakai android.os.AsyncTask",
            noClasses().should().dependOnClassesThat().haveFullyQualifiedName("android.os.AsyncTask")
                .because("AsyncTask deprecated; pakai coroutine (guard Threading)")
                .allowEmptyShould(true),
            JavaClass.Predicates.resideInAPackage("$ROOT..")
        )
    )

    private companion object {
        const val ROOT = "com.voltcare.app"
        const val MAX_DETAIL_PER_RULE = 40
        const val MAX_LINE = 220
    }
}
