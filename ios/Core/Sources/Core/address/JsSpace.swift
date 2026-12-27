/// Whitespace as JavaScript's `\s` matches it, as a regex character-class body: the ASCII
/// set plus the Unicode spaces. A share written by another app may use any of them.
let jsSpaceCharacters = " \\t\\n\\u000B\\f\\r\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF"
