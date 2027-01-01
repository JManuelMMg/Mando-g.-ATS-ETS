// Complemento de Cabina 18 para American Truck Simulator.
// Lee del juego qué está encendido y se lo dice a Cabina18-PC.exe, en esta misma PC. No cambia nada del juego.
#include <winsock2.h>
#include <string.h>
#include "sdk/scssdk_telemetry.h"

// El número de cada dato es su lugar en la tabla: el mismo de Game.kt. Los nuevos van al final.
struct Channel { const char *name; scs_value_type_t type; };
static const Channel channels[] = {
    {"truck.electric.enabled", SCS_VALUE_TYPE_bool},        // 0
    {"truck.engine.enabled", SCS_VALUE_TYPE_bool},          // 1
    {"truck.brake.parking", SCS_VALUE_TYPE_bool},           // 2
    {"truck.brake.motor", SCS_VALUE_TYPE_bool},             // 3
    {"truck.lblinker", SCS_VALUE_TYPE_bool},                // 4
    {"truck.rblinker", SCS_VALUE_TYPE_bool},                // 5
    {"truck.hazard.warning", SCS_VALUE_TYPE_bool},          // 6
    {"truck.light.parking", SCS_VALUE_TYPE_bool},           // 7
    {"truck.light.beam.low", SCS_VALUE_TYPE_bool},          // 8
    {"truck.light.beam.high", SCS_VALUE_TYPE_bool},         // 9
    {"truck.light.beacon", SCS_VALUE_TYPE_bool},            // 10
    {"truck.wipers", SCS_VALUE_TYPE_bool},                  // 11
    {"truck.differential_lock", SCS_VALUE_TYPE_bool},       // 12
    {"truck.lift_axle", SCS_VALUE_TYPE_bool},               // 13
    {"truck.trailer.lift_axle", SCS_VALUE_TYPE_bool},       // 14
    {"truck.cruise_control", SCS_VALUE_TYPE_float},         // 15: velocidad; 0 es apagado
    {"truck.brake.retarder", SCS_VALUE_TYPE_u32},           // 16: nivel
    {"trailer.connected", SCS_VALUE_TYPE_bool},             // 17
};
static const int COUNT = sizeof channels / sizeof *channels;
static const unsigned short PORT = 28461;
static const ULONGLONG EVERY = 250; // repite aunque no cambie nada, para que la PC sepa que sigue aquí

static SOCKET sock = INVALID_SOCKET;
static scs_u32_t known, on; // un bit por dato: si el juego lo dijo, y si está encendido
static unsigned char level;
static unsigned char sent[14];
static ULONGLONG last;

static SCSAPI_VOID on_value(const scs_string_t, const scs_u32_t, const scs_value_t *const v, const scs_context_t context)
{
    const int i = (int)(size_t)context;
    const scs_u32_t bit = 1u << i;
    known &= ~bit;
    on &= ~bit;
    if (!v) return; // ahora no hay ese dato: por ejemplo, sin camión
    bool set = false;
    switch (v->type) {
    case SCS_VALUE_TYPE_bool: set = v->value_bool.value != 0; break;
    case SCS_VALUE_TYPE_float: set = v->value_float.value > 0; break;
    case SCS_VALUE_TYPE_u32: level = v->value_u32.value > 255 ? 255 : (unsigned char)v->value_u32.value; set = level > 0; break;
    default: return;
    }
    known |= bit;
    if (set) on |= bit;
}

static void put(unsigned char *p, scs_u32_t v) { for (int i = 0; i < 4; i++) p[i] = (unsigned char)(v >> (24 - 8 * i)); }

static SCSAPI_VOID on_frame(const scs_event_t, const void *const, const scs_context_t)
{
    unsigned char b[14] = {'C', '1', '8', 'J', 1};
    put(b + 5, known);
    put(b + 9, on);
    b[13] = level;
    const ULONGLONG now = GetTickCount64();
    if (!memcmp(b, sent, sizeof b) && now - last < EVERY) return;
    memcpy(sent, b, sizeof b);
    last = now;
    sockaddr_in to = {};
    to.sin_family = AF_INET;
    to.sin_port = htons(PORT);
    to.sin_addr.s_addr = htonl(INADDR_LOOPBACK); // nunca sale de esta PC
    sendto(sock, (const char *)b, sizeof b, 0, (const sockaddr *)&to, sizeof to);
}

extern "C" SCSAPI_RESULT scs_telemetry_init(const scs_u32_t version, const scs_telemetry_init_params_t *const params)
{
    if (version != SCS_TELEMETRY_VERSION_1_00 && version != SCS_TELEMETRY_VERSION_1_01) return SCS_RESULT_unsupported;
    const scs_telemetry_init_params_v101_t *const p = static_cast<const scs_telemetry_init_params_v101_t *>(params);
    WSADATA data;
    if (WSAStartup(MAKEWORD(2, 2), &data)) return SCS_RESULT_generic_error;
    sock = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    u_long yes = 1; // el juego nunca espera por la red
    if (sock == INVALID_SOCKET || ioctlsocket(sock, FIONBIO, &yes) || p->register_for_event(SCS_TELEMETRY_EVENT_frame_end, on_frame, NULL) != SCS_RESULT_ok) {
        if (sock != INVALID_SOCKET) closesocket(sock);
        sock = INVALID_SOCKET;
        WSACleanup();
        p->common.log(SCS_LOG_TYPE_error, "Cabina 18: no pudo empezar");
        return SCS_RESULT_generic_error;
    }
    known = on = 0;
    level = 0;
    last = 0;
    memset(sent, 0, sizeof sent);
    // Si esta versión del juego no tiene un dato, queda sin saberse y los demás siguen.
    for (int i = 0; i < COUNT; i++)
        p->register_for_channel(channels[i].name, SCS_U32_NIL, channels[i].type, SCS_TELEMETRY_CHANNEL_FLAG_no_value, on_value, (scs_context_t)(size_t)i);
    p->common.log(SCS_LOG_TYPE_message, "Cabina 18: listo");
    return SCS_RESULT_ok;
}

extern "C" SCSAPI_VOID scs_telemetry_shutdown(void)
{
    if (sock == INVALID_SOCKET) return;
    closesocket(sock);
    sock = INVALID_SOCKET;
    WSACleanup();
}
