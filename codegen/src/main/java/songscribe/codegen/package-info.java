/**
 * Build-time programs that generate a class of constants from a properties file, and that check that
 * the app reads each constant. Run each one in a process of its own, never in the Gradle daemon:
 * FlatLaf keeps the defaults sources that a program registers in a static list, which would outlive
 * the build.
 */
@NullMarked
package songscribe.codegen;

import org.jspecify.annotations.NullMarked;
