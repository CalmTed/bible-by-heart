// sqlite as Windows itself ships it (System32\winsqlite3.dll), declared by the Windows SDK, so
// the Windows tests run the stores on real sqlite without a copy of it in the repo.
#include <winsqlite/winsqlite3.h>
