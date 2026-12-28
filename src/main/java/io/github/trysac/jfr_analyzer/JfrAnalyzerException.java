package io.github.trysac.jfr_analyzer;

/** Base error of the library; every failure carries a stable machine-readable code. */
public final class JfrAnalyzerException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /** Code: the file is not a JFR recording. */
  public static final String NOT_A_JFR_FILE = "not_a_jfr_file";

  /** Code: the file cannot be read. */
  public static final String CANNOT_READ = "cannot_read";

  /** Code: an argument is invalid. */
  public static final String BAD_ARGUMENT = "bad_argument";

  /** Code: an output file cannot be written. */
  public static final String IO_ERROR = "io_error";

  private static final int MAX_MESSAGE = 200;

  private final String code;

  /**
   * Creates the error.
   *
   * @param code the stable machine-readable code
   * @param message a human-readable message, cut to 200 characters
   */
  public JfrAnalyzerException(String code, String message) {
    super(clip(message));
    this.code = code;
  }

  /**
   * Returns the stable machine-readable code.
   *
   * @return the code
   */
  public String code() {
    return code;
  }

  /**
   * Cuts a text to the maximum message length.
   *
   * @param text the text
   * @return the text, at most 200 characters
   */
  static String clip(String text) {
    return text.length() <= MAX_MESSAGE ? text : text.substring(0, MAX_MESSAGE);
  }
}
