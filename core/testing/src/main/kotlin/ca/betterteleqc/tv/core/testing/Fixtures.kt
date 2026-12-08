package ca.betterteleqc.tv.core.testing

import java.io.InputStream

/** Reads fixtures from the test classpath, e.g. `Fixtures.read("applicaster/home.json")`. */
object Fixtures {
    /** [path] is relative to the classpath root; fixtures usually live in `src/test/resources/`. */
    fun read(path: String): String =
        stream(path)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

    /** Opens [path] as a stream (binary fixtures, or parsers that take an InputStream). Close it. */
    fun stream(path: String): InputStream = requireNotNull(open(path)) { "Fixture not found on classpath: $path" }

    private fun open(path: String) =
        Thread.currentThread().contextClassLoader?.getResourceAsStream(path)
            ?: Fixtures::class.java.classLoader?.getResourceAsStream(path)
}
