// vJoyInterface.dll de mentira para probar el .exe en Wine: anota cada llamada.
#include <windows.h>
#include <stdio.h>
#include <stdlib.h>
#define API __declspec(dllexport)
static void log_(const char *s, long a, unsigned b, unsigned c) { FILE *f = fopen("vjoy.log", "a"); fprintf(f, "%s %ld %u %x\n", s, a, b, c); fclose(f); }
API BOOL vJoyEnabled(void) { return TRUE; }
API int GetVJDButtonNumber(UINT id) { return getenv("VJ_BOTONES") ? atoi(getenv("VJ_BOTONES")) : 32; }
API BOOL GetVJDAxisExist(UINT id, UINT axis) { return TRUE; }
API BOOL AcquireVJD(UINT id) { log_("acquire", 0, id, 0); return TRUE; }
API BOOL SetAxis(LONG v, UINT id, UINT axis) { log_("axis", v, id, axis); return TRUE; }
API BOOL SetBtn(BOOL v, UINT id, UCHAR b) { log_("btn", v, id, b); return TRUE; }
API VOID RelinquishVJD(UINT id) { log_("relinquish", 0, id, 0); }
