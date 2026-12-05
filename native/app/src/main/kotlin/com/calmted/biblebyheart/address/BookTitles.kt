package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * What the 66 books are called, long and short, in every language book names are given in.
 * These are scripture data, not interface text: an address takes the language of its
 * translation, so a Russian address reads in Russian inside an English or Ukrainian interface.
 */
object BookTitles {
    /** The full title, as an address is written with it: "Genesis", "Буття". */
    fun long(book: Int, language: BookNameLanguage): String = titles(language)[book].first

    /**
     * The abbreviation, as a list of books shows it: "Gen", "Бут". A language with no
     * abbreviation of its own for a book shows the English one.
     */
    fun short(book: Int, language: BookNameLanguage): String =
        titles(language)[book].second ?: ENGLISH[book].second ?: ENGLISH[book].first

    /**
     * Every spelling an address in [language] is read with: the full title, the language's own
     * abbreviation (never the English one [short] shows in its place) and the [BookAliases].
     */
    fun spellings(book: Int, language: BookNameLanguage): List<String> {
        val (long, short) = titles(language)[book]
        return (listOfNotNull(long, short) + BookAliases.of(book, language)).distinct()
    }

    private fun titles(language: BookNameLanguage): List<Pair<String, String?>> = when (language) {
        BookNameLanguage.ENGLISH -> ENGLISH
        BookNameLanguage.UKRAINIAN -> UKRAINIAN
        BookNameLanguage.RUSSIAN -> RUSSIAN
    }

    private val ENGLISH: List<Pair<String, String?>> = listOf(
        "Genesis" to "Gen",
        "Exodus" to "Exo",
        "Leviticus" to "Lev",
        "Numbers" to "Num",
        "Deuteronomy" to "Deu",
        "Joshua" to "Josh",
        "Judges" to "Judg",
        "Ruth" to "Ruth",
        "1 Samuel" to "1 Sam",
        "2 Samuel" to "2 Sam",
        "1 Kings" to "1 Kin",
        "2 Kings" to "2 Kin",
        "1 Chronicles" to "1 Chr",
        "2 Chronicles" to "2 Chr",
        "Ezra" to "Ezr",
        "Nehemiah" to "Neh",
        "Esther" to "Esth",
        "Job" to "Job",
        "Psalm" to "Ps",
        "Proverbs" to "Prov",
        "Ecclesiastes" to "Eccl",
        "Song of Solomon" to "Song",
        "Isaiah" to "Isa",
        "Jeremiah" to "Jer",
        "Lamentations" to "Lam",
        "Ezekiel" to "Ezek",
        "Daniel" to "Dan",
        "Hosea" to "Hos",
        "Joel" to "Joel",
        "Amos" to "Am",
        "Obadiah" to "Oba",
        "Jonah" to "Jona",
        "Micah" to "Mic",
        "Nahum" to "Nah",
        "Habakkuk" to "Hab",
        "Zephaniah" to "Zeph",
        "Haggai" to "Hag",
        "Zechariah" to "Zech",
        "Malachi" to "Mal",
        "Matthew" to "Mat",
        "Mark" to "Mar",
        "Luke" to "Luk",
        "John" to "John",
        "Acts" to "Acts",
        "Romans" to "Rom",
        "1 Corinthians" to "1 Cor",
        "2 Corinthians" to "2 Cor",
        "Galatians" to "Gal",
        "Ephesians" to "Eph",
        "Philippians" to "Phil",
        "Colossians" to "Col",
        "1 Thessalonians" to "1 Ths",
        "2 Thessalonians" to "2 Ths",
        "1 Timothy" to "1 Tim",
        "2 Timothy" to "2 Tim",
        "Titus" to "Tit",
        "Philemon" to "Phlm",
        "Hebrews" to "Heb",
        "James" to "Jam",
        "1 Peter" to "1 Pet",
        "2 Peter" to "2 Pet",
        "1 John" to "1 Jn",
        "2 John" to "2 Jn",
        "3 John" to "3 Jn",
        "Jude" to "Jud",
        "Revelation" to "Rev",
    )

    private val UKRAINIAN: List<Pair<String, String?>> = listOf(
        "Буття" to "Бут",
        "Вихід" to "Вих",
        "Левіт" to "Лев",
        "Числа" to "Чис",
        "Повторення" to "Повт",
        "Ісуса Навіна" to "І Н",
        "Сідді" to "Суд",
        "Рут" to "Рут",
        "1 Самуїла" to "1 Сам",
        "2 Самуїла" to "2 Сам",
        "1 Царів" to "1 Цар",
        "2 Царів" to "2 Цар",
        "1 Хронік" to "1 Хр",
        "2 Хронік" to "2 Хр",
        "Ездри" to "Ез",
        "Неємії" to "Неєм",
        "Естер" to "Ест",
        "Йова" to "Йов",
        "Псалом" to "Пс",
        "Приповісті" to "Прип",
        "Екклезіаста" to "Еккл",
        "Пісні пісень" to "Пісн",
        "Ісаї" to "Іс",
        "Єремії" to "Єр",
        "Плач Єремії" to "Пл Єр",
        "Єзекіїла" to "Єз",
        "Даниїла" to "Дан",
        "Осії" to "Ос",
        "Йоіла" to "Йоіл",
        "Амоса" to "Ам",
        "Авдія" to "Авд",
        "Йони" to "Йони",
        "Михея" to "Мих",
        "Наума" to "Наум",
        "Аввакума" to "Ав",
        "Софонії" to "Соф",
        "Аггея" to "Аг",
        "Захарії" to "Зах",
        "Малахії" to "Мал",
        "Матвія" to "Мт",
        "Марка" to "Мр",
        "Луки" to "Лк",
        "Івана" to "Ів",
        "Дії" to "Дії",
        "Римлян" to "Рим",
        "1 Коринтян" to "1 Кор",
        "2 Коринтян" to "2 Кор",
        "Галатів" to "Гал",
        "Ефесян" to "Еф",
        "Филип'ян" to "Флп",
        "Колосян" to "Кол",
        "1 Солунян" to "1 Сол",
        "2 Солунян" to "2 Сол",
        "1 Тимофія" to "1 Тим",
        "2 Тимофія" to "2 Тим",
        "Тита" to "Тита",
        "Филимона" to "Флм",
        "Євреїв" to "Євр",
        "Якова" to "Як",
        "1 Петра" to "1 Пет",
        "2 Петра" to "2 Пет",
        "1 Івана" to "1 Ів",
        "2 Івана" to "2 Ів",
        "3 Івана" to "3 Ів",
        "Юди" to "Юди",
        "Об'явлення" to "Об",
    )

    /**
     * The Синодальний's titles. It names 1-2 Samuel "1-2 Царств" and 1-2 Kings "3-4 Царств".
     * Its abbreviations for 1-2 Samuel, "1 Цар" and "2 Цар", are left out: they are the
     * Ukrainian abbreviations of 1-2 Kings, and one spelling must not name two books.
     */
    private val RUSSIAN: List<Pair<String, String?>> = listOf(
        "Бытие" to "Быт",
        "Исход" to "Исх",
        "Левит" to "Лев",
        "Числа" to "Чис",
        "Второзаконие" to "Втор",
        "Иисуса Навина" to "Нав",
        "Судей" to "Суд",
        "Руфь" to "Руф",
        "1 Царств" to null,
        "2 Царств" to null,
        "3 Царств" to "3 Цар",
        "4 Царств" to "4 Цар",
        "1 Паралипоменон" to "1 Пар",
        "2 Паралипоменон" to "2 Пар",
        "Ездры" to "Езд",
        "Неемии" to "Неем",
        "Есфирь" to "Есф",
        "Иова" to "Иов",
        "Псалтирь" to "Пс",
        "Притчи" to "Притч",
        "Екклесиаст" to "Еккл",
        "Песнь Песней" to "Песн",
        "Исаии" to "Ис",
        "Иеремии" to "Иер",
        "Плач Иеремии" to "Плач",
        "Иезекииля" to "Иез",
        "Даниила" to "Дан",
        "Осии" to "Ос",
        "Иоиля" to "Иоил",
        "Амоса" to "Ам",
        "Авдия" to "Авд",
        "Ионы" to "Иона",
        "Михея" to "Мих",
        "Наума" to "Наум",
        "Аввакума" to "Авв",
        "Софонии" to "Соф",
        "Аггея" to "Агг",
        "Захарии" to "Зах",
        "Малахии" to "Мал",
        "Матфея" to "Мф",
        "Марка" to "Мк",
        "Луки" to "Лк",
        "Иоанна" to "Ин",
        "Деяния" to "Деян",
        "Римлянам" to "Рим",
        "1 Коринфянам" to "1 Кор",
        "2 Коринфянам" to "2 Кор",
        "Галатам" to "Гал",
        "Ефесянам" to "Еф",
        "Филиппийцам" to "Флп",
        "Колоссянам" to "Кол",
        "1 Фессалоникийцам" to "1 Фес",
        "2 Фессалоникийцам" to "2 Фес",
        "1 Тимофею" to "1 Тим",
        "2 Тимофею" to "2 Тим",
        "Титу" to "Тит",
        "Филимону" to "Флм",
        "Евреям" to "Евр",
        "Иакова" to "Иак",
        "1 Петра" to "1 Пет",
        "2 Петра" to "2 Пет",
        "1 Иоанна" to "1 Ин",
        "2 Иоанна" to "2 Ин",
        "3 Иоанна" to "3 Ин",
        "Иуды" to "Иуд",
        "Откровение" to "Откр",
    )
}
