package ca.betterteleqc.tv.core.testing

/** Reads fixtures from the test classpath, e.g. `Fixtures.read("applicaster/home.json")`. */
object Fixtures {
    /** [path] is relative to the classpath root; fixtures usually live in `src/test/resources/`. */
    fun read(path: String): String =
        requireNotNull(open(path)) { "Fixture not found on classpath: $path" }
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

    private fun open(path: String) =
        Thread.currentThread().contextClassLoader?.getResourceAsStream(path)
            ?: Fixtures::class.java.classLoader?.getResourceAsStream(path)
}
