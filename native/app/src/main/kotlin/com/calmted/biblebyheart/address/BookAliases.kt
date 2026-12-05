package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * Further spellings of the books that an address is read with, beside the long and short titles
 * of [BookTitles]: the abbreviations other apps share ("Mt", "Jn", "Psalms") and the titles the
 * Ukrainian translations use themselves (Іоана, Йоана, Kulish's spellings). A bundled table, so a
 * shared reference is recognized with no network.
 *
 * No spelling names two books in any language, and none repeats a title [BookTitles] already
 * gives. Russian has none of its own.
 */
internal object BookAliases {
    /** The further spellings of [book] in [language]. */
    fun of(book: Int, language: BookNameLanguage): List<String> = when (language) {
        BookNameLanguage.ENGLISH -> ENGLISH[book]
        BookNameLanguage.UKRAINIAN -> UKRAINIAN[book]
        BookNameLanguage.RUSSIAN -> emptyList()
    }

    private val ENGLISH: List<List<String>> = listOf(
        listOf("Gn", "Ge"), // Gen
        listOf("Ex", "Exod"), // Exo
        listOf("Lv"), // Lev
        listOf("Nm", "Nu"), // Num
        listOf("Dt", "Deut"), // Deu
        listOf("Jos", "Jsh"), // Josh
        listOf("Jdg", "Jgs"), // Judg
        listOf("Ru", "Rth"), // Ruth
        listOf("1Sam", "1 Sm", "1 Sa", "1Sa"), // 1Sam
        listOf("2Sam", "2 Sm", "2 Sa", "2Sa"), // 2Sam
        listOf("1Kin", "1 Kgs", "1 Ki", "1Ki"), // 1Kin
        listOf("2Kin", "2 Kgs", "2 Ki", "2Ki"), // 2Kin
        listOf("1Chr", "1 Ch", "1Ch"), // 1Chr
        listOf("2Chr", "2 Ch", "2Ch"), // 2Chr
        listOf(), // Ezr
        listOf("Ne"), // Neh
        listOf("Est"), // Esth
        listOf("Jb"), // Job
        listOf("Psalms", "Pss", "Psa"), // Ps
        listOf("Prv", "Pr"), // Prov
        listOf("Ec"), // Eccl
        listOf("Song of Songs", "Sos", "Sng", "Canticles"), // Song
        listOf("Is"), // Isa
        listOf("Jr"), // Jer
        listOf("Lm"), // Lam
        listOf("Ezk", "Eze"), // Ezek
        listOf("Dn"), // Dan
        listOf("Ho"), // Hos
        listOf("Jl"), // Joel
        listOf("Amo"), // Am
        listOf("Ob", "Obad"), // Oba
        listOf("Jon", "Jnh"), // Jona
        listOf("Mi"), // Mic
        listOf("Na"), // Nah
        listOf(), // Hab
        listOf("Zep", "Zp"), // Zeph
        listOf("Hg"), // Hag
        listOf("Zec", "Zc"), // Zech
        listOf("Ml"), // Mal
        listOf("Mt", "Matt"), // Mat
        listOf("Mk", "Mrk"), // Mar
        listOf("Lk"), // Luk
        listOf("Jn", "Jhn"), // John
        listOf("Ac", "Act"), // Acts
        listOf("Rm", "Ro"), // Rom
        listOf("1Cor", "1 Co", "1Co"), // 1Cor
        listOf("2Cor", "2 Co", "2Co"), // 2Cor
        listOf("Ga"), // Gal
        listOf("Ephes"), // Eph
        listOf("Php"), // Phil
        listOf(), // Col
        listOf("1 Thess", "1Thess", "1 Th", "1Th"), // 1Ths
        listOf("2 Thess", "2Thess", "2 Th", "2Th"), // 2Ths
        listOf("1Tim", "1 Ti", "1Ti"), // 1Tim
        listOf("2Tim", "2 Ti", "2Ti"), // 2Tim
        listOf("Tt"), // Tit
        listOf("Phm", "Phlmn", "Philem"), // Phlm
        listOf(), // Heb
        listOf("Jas", "Jm"), // Jam
        listOf("1Pet", "1 Pt", "1Pt", "1 Pe", "1Pe"), // 1Pet
        listOf("2Pet", "2 Pt", "2Pt", "2 Pe", "2Pe"), // 2Pet
        listOf("1John", "1Jn", "1 Jhn", "1 Jo", "1Jo"), // 1Jn
        listOf("2John", "2Jn", "2 Jhn", "2 Jo", "2Jo"), // 2Jn
        listOf("3John", "3Jn", "3 Jhn", "3 Jo", "3Jo"), // 3Jn
        listOf("Jde", "Jd"), // Jud
        listOf("Rv", "Revelations"), // Rev
    )

    private val UKRAINIAN: List<List<String>> = listOf(
        listOf(), // Gen
        listOf(), // Exo
        listOf("Левит"), // Lev
        listOf(), // Num
        listOf("Второзаконня", "Повторення Закону"), // Deu
        listOf("Книга Ісуса Навина", "Іс. Н", "Ісус Навин", "Ісуса Навина"), // Josh
        listOf("Судді", "Суддів", "Книга Суддів"), // Judg
        listOf("Книга Рути"), // Ruth
        listOf("І Книга Самуїла", "1-а Самуїлова"), // 1Sam
        listOf("ІІ Книга Самуїла", "2-а Самуїлова"), // 2Sam
        listOf("І Книга Царів", "1-а царів"), // 1Kin
        listOf("ІІ Книга Царів", "2-а царів"), // 2Kin
        listOf("І Хроніка", "1-а хроніки"), // 1Chr
        listOf("ІІ Хроніка", "2-а хроніки"), // 2Chr
        listOf("Книга Езри", "Езд", "Ездра"), // Ezr
        listOf("Книга Неємії", "Неемія", "Неемії"), // Neh
        listOf("Книга Естери", "Естери"), // Esth
        listOf("Книга Іова"), // Job
        listOf("Псалми", "Псалтир", "Псальми", "Псалмів"), // Ps
        listOf("Приповідки", "Приповістей"), // Prov
        listOf("Проповідник", "Екклезіяст"), // Eccl
        listOf("Пісня Пісень", "Пісня над піснями", "Пісня"), // Song
        listOf("Книга Пророка Ісаї", "Ісая"), // Isa
        listOf("Книга Пророка Єремії", "Єремія"), // Jer
        listOf("Плач"), // Lam
        listOf("Книга Пророка Єзекиїла", "Єзекіїль"), // Ezek
        listOf("Книга Пророка Даниїла", "Даниїл"), // Dan
        listOf("Пророк Осія", "Осія"), // Hos
        listOf("Пророк Йоіл", "Йоїл"), // Joel
        listOf("Пророк Амос", "Амос"), // Am
        listOf("Пророк Авдій", "Овдій"), // Oba
        listOf("Пророк Йона", "Йона"), // Jona
        listOf("Пророк Міхей", "Михей"), // Mic
        listOf("Пророк Наум"), // Nah
        listOf("Пророк Авакум", "Авв", "Авакум"), // Hab
        listOf("Пророк Софонія", "Софонія"), // Zeph
        listOf("Пророк Аггей", "Агг", "Огій"), // Hag
        listOf("Пророк Захарія", "Захарія"), // Zech
        listOf("Пророк Малахія"), // Mal
        listOf("Матфея", "Матфія", "Євангелія від Матея", "Євангелия від сьв. Маттея", "Від Матвія", "Матей", "Матфей"), // Mat
        listOf("Мк", "Євангелія від Марка", "Євангелия від сьв. Марка", "Від Марка"), // Mar
        listOf("Лука", "Євангелія від Луки", "Євангелия від сьв. Луки", "Від Луки"), // Luk
        listOf("Іоана", "Йоана", "Євангелія від Йоана", "Євангелия від сьв. Йоана", "Від Івана", "Йоан", "Іван"), // John
        listOf("Діяння Апостолів", "Діяння Сьвятих Апостолів", "Дії Апостолів", "Діяння"), // Acts
        listOf("Послання до Римлян", "До Римлян Посланнє сьв. Ап. Павла", "До римлян"), // Rom
        listOf("Перше послання до Корінтян", "До Коринтян перве Посланнє Сьв. Ап. Павла", "1-е до коринтян"), // 1Cor
        listOf("Друге послання до Корінтян", "До Коринтян друге Посланнє сьв. Ап. Павла", "2-е до коринтян"), // 2Cor
        listOf("Послання до Галатів", "До Галат Посланнє сьв. Ап. Павла", "До галатів"), // Gal
        listOf("Послання до Ефесян", "До Єфесян Посланнє сьв. Ап. Павла", "До ефесян"), // Eph
        listOf("Послання до Филип'ян", "До Филипян Посланнє сьв. Ап. Павла", "До филип`ян", "Филип’ян"), // Phil
        listOf("Послання до Колосян", "До Колосян Посланнє сьв. Ап. Павла", "До колосян"), // Col
        listOf("Перше послання до Солунян", "До Солунян перве Посланнє сьв. Ап. Павла", "1-е до солунян"), // 1Ths
        listOf("Друге послання до Солунян", "До Солунян друге Посланнє сьв. Ап. Павла", "2-е до солунян"), // 2Ths
        listOf("Перше послання до Тимотея", "До Тимотея перве Посланнє сьв. Ап. Павла", "1-е Тимофію"), // 1Tim
        listOf("Друге послання до Тимотея", "До Тимотея друге Посланнє сьв. Ап. Павла", "2-е Тимофію"), // 2Tim
        listOf("Послання до Тита", "Тит", "До Тита Посланнє сьв. Ап. Павла", "До Тита"), // Tit
        listOf("Послання до Филимона", "До Филимона Посланнє сьв. Ап. Павла", "До Филимона"), // Phlm
        listOf("Послання до Євреїв", "До Жидів Посланнє сьв. Ап. Павла", "До євреїв"), // Heb
        listOf("Послання Апостола Якова", "Сьв. Ап. Якова Соборне Посланнє"), // Jam
        listOf("Перше послання Апостола Петра", "Сьв. Ап. Петра перве Соборне Посланнє", "1-е Петра", "1 Пт"), // 1Pet
        listOf("Друге послання Апостола Петра", "Сьв. Ап. Петра друге Соборне Посланнє", "2-е Петра", "2 Пт"), // 2Pet
        listOf("Перше послання Йоана Богослова", "Сьв. Ап. Йоана перве Соборне Посланнє", "1-е Івана"), // 1Jn
        listOf("Друге послання Йоана Богослова", "Сьв. Ап. Йоана друге Соборне Посланнє", "2-е Івана"), // 2Jn
        listOf("Третє послання Йоана Богослова", "Сьв. Ап. Йоана третє Соборне Посланнє", "3-е Івана"), // 3Jn
        listOf("Послання Апостола Юди", "Юд", "Сьв. Ап. Юди Соборне Посланнє", "Юда"), // Jud
        listOf("Одкровення Йоана Богослова", "Одкриттє сьв. Йоана Богослова", "Об`явлення", "Об’явлення"), // Rev
    )
}
