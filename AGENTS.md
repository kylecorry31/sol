## Tests and lint

- `./gradlew test`: run the unit and property tests. Use `--tests` to run some of them, such as `--tests '*PropertyTest'`
- `./gradlew detekt`: run Detekt linting on `src/main/kotlin`. Its config and baseline are in `config/detekt`, and the Orion `NoRecursion` rule is on
- `./gradlew build detekt`: what CI runs. Run it before finishing a change

## Property tests

Property tests use lynx, live beside the unit tests in `src/test`, and are named `*PropertyTest`. Do not pass `seed`: `gradle.properties` sets it to 1 so that every run checks the same inputs. Use lynx's default iterations and steps. Only override them when there is a clear reason, such as a test too slow to run that many times, and comment why. The nightly workflow runs them with a random seed and 100 times the iterations.

Only write one where generated inputs can find something examples can't: a large space of inputs or operation sequences, such as round trips, parsers, geometry, and stateful structures. Do not write one for behavior the unit tests already cover, for simple field mappings, or for guards and state tables that a few examples can list in full.

The reader must be able to confirm the check is correct, so keep them very clean:
- The test name is the invariant: a backtick string stating what must always be true. Test one invariant per test
- Make the generated states and the invariant easy to see, using named generators and checks instead of long chains of conditions
- The test name states the invariant, so do not repeat it in a comment. Only comment a test for what the name cannot say, such as a tolerance, an unchecked case or a known bug
- Comment them well. Say on the class what is under test and what is generated, and on generators and checks what they produce, including any bias, tolerance, or excluded input and the reason for it.

Generators shared between tests live in `src/test/kotlin/com/kylecorry/sol/tests/PropertyGenerators.kt`.

When one fails, decide whether the library or the test is wrong before changing either.
