/// The old app's state as it wrote it at 0.1.1, shared by the tests of the move and of the restore.
enum OldSampleState {
    static let json = """
        {
          "version": "0.1.1",
          "passages": [
            {
              "id": 898389436,
              "address": { "bookIndex": 42, "startChapterNum": 2, "startVerseNum": 15, "endChapterNum": 2, "endVerseNum": 16 },
              "verseText": "For God so loved the world, that he gave his only Son.",
              "verseTranslation": 1,
              "dateCreated": 1796029200000,
              "dateEdited": 1796029300000,
              "minIntervalDaysNum": 3,
              "selectedLevel": 2,
              "maxLevel": 3,
              "upgradeDates": { "1": 1796029200000, "2": 1796100000000, "3": 1796200000000, "4": 0, "5": 0 },
              "isNewLevelAwalible": true,
              "tags": ["Favourites"],
              "isReminderOn": true,
              "isCollapsed": true
            },
            {
              "id": 5551,
              "address": { "bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null },
              "verseText": "На початку",
              "verseTranslation": 912345678,
              "dateCreated": 1796029200000,
              "dateEdited": 1796029200000,
              "selectedLevel": 1,
              "maxLevel": 1,
              "tags": [],
              "isReminderOn": false,
              "isCollapsed": false
            }
          ],
          "testsHistory": [
            {
              "i": 1, "si": 9285709, "pi": 898389436,
              "td": [[1796029213000, 1796029220000]],
              "f": true, "l": 21,
              "d": { "missingWords": [2, 5], "showAddressOrFirstWords": true, "sentenceRange": [0, 1] },
              "en": 2, "et": ["wrongWord", "downgrading"],
              "wa": [ { "bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null } ],
              "wp": [5551], "ww": [[3, "loved"]]
            },
            {
              "i": 2, "si": 777, "pi": 123,
              "td": [[1796000000000, 1796000005000]],
              "f": true, "l": 50, "d": {}, "en": 0, "et": [], "wa": [], "wp": [], "ww": []
            }
          ],
          "testsActive": [],
          "settings": {
            "langCode": "ua",
            "theme": "dark",
            "devModeEnabled": true,
            "hapticsEnabled": false,
            "autoIncreaseLevel": false,
            "leftSwipeTag": "Archived",
            "remindersEnabled": true,
            "remindersSmartTime": false,
            "translations": [
              { "id": 1, "editable": false, "name": "ESV®", "sourceId": "esv", "addressLanguage": "en", "isDefault": true },
              { "id": 912345678, "editable": true, "name": "Моя", "sourceId": null, "addressLanguage": "ua", "isDefault": false }
            ],
            "homeScreenWeeklyMetric": "minutes",
            "trainModesList": [
              { "id": 3, "editable": false, "name": "Default training mode", "enabled": true,
                "length": 10, "translation": 0, "includeTags": [], "excludeTags": ["Archived"],
                "testAsLevel": null, "sort": "oldestToTrain" },
              { "id": 41, "editable": true, "name": "Mine", "enabled": false,
                "length": "7", "translation": 912345678, "includeTags": ["Favourites"], "excludeTags": [],
                "testAsLevel": 4, "sort": "resentlyCreated" }
            ],
            "activeTrainModeId": 41
          }
        }
        """
}
