# Security notes

## Threat model

`io.github.trysac:jfr-analyzer` is a library and a command line that read local files. It makes no network access and starts no process.

Defended:

- **Untrusted input**: the reader checks the JFR magic bytes before parsing and turns parse failures into `not_a_jfr_file`. Arguments are validated; limits below 1 and `--top` outside 1 to 100000 are rejected with `bad_argument`.
- **Unbounded output growth**: each section keeps at most 1,000 groups by default and folds the rest into `other`. Stacks are read up to 2,048 frames per event, and error messages are cut to 200 characters.
- **Markup injection in HTML**: every name is escaped, and the HTML has no script and no network address.
- **Unsafe deserialization**: none. The library does not deserialize untrusted objects.

Not defended:

- **Resource use on hostile recordings**: the JDK parser reads the whole file; a very large or crafted recording can use much time and memory before the caps apply. GC pause samples are kept up to 1,000,000 values.
- **File authenticity**: the library does not verify who wrote a recording or whether it was altered.
- **Path handling**: paths are used as given. Symbolic links are followed, and the command line writes output to any path it can open for writing.
- **Sensitive data in reports**: reports contain class names, method names and line numbers from the recording and are written in clear text.

## Publishing

The package is not published. Releases are git tags built from the repository.

To report a vulnerability, see [SECURITY.md](../SECURITY.md).
