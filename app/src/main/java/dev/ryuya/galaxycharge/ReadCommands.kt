package dev.ryuya.galaxycharge

/** 読み取り専用の固定コマンドだけを使い、画面入力や端末の出力をコマンドに埋め込まない。 */
internal object ReadCommands {
    private val fieldName = Regex("[a-z0-9_]+")
    val fields =
        listOf(
            "status",
            "health",
            "capacity",
            "temp",
            "batt_temp",
            "lrp",
            "voltage_now",
            "batt_voltage_now",
            "voltage_avg",
            "batt_current_ua_now",
            "current_now",
            "current_avg",
            "charge_counter",
            "charge_full",
            "charging_type",
            "chg_type",
            "chg_info",
            "hv_charger_status",
            "pd_disable",
            "siop_level",
            "siop_activated",
            "direct_charging_status",
            "direct_charging_chg_status",
            "direct_charging_iin",
            "direct_charging_step",
            "direct_charging_ratio",
            "dc_vbus",
            "dc_op_mode",
            "chg_temp",
            "dchg_temp",
            "usb_temp",
            "batt_wpc_temp",
            "sub_chg_temp",
            "sub_bat_temp",
            "blkt_temp",
            "batt_current_event",
            "batt_misc_event",
            "batt_full_capacity",
            "batt_slate_mode",
            "batt_swelling_control",
            "time_to_full_now",
            "voter_status",
            "charger_ic_name",
            "fg_full_voltage",
            "fg_cycle",
            "fg_asoc",
            "battery_cycle",
            "pass_through",
            "store_mode",
            "check_ps_ready",
        ).also { require(it.all(fieldName::matches)) }
    private val fieldNames = fields.joinToString(" ")

    // 標準名を優先する。別名の場合は本体用の電池を一つに絞れるときだけ使う。
    private val selectBattery = $$"""
        supplies=/sys/class/power_supply
        supply=
        for candidate in "$supplies/battery" "$supplies"/*; do
            [ -d "$candidate" ] || continue
            if [ -f "$candidate/type" ]; then
                [ "$(head -c 64 "$candidate/type" 2>/dev/null)" = Battery ] || continue
            elif [ "$candidate" != "$supplies/battery" ]; then
                continue
            fi
            if [ -f "$candidate/scope" ] && [ "$(head -c 64 "$candidate/scope" 2>/dev/null)" = Device ]; then
                continue
            fi
            if [ -f "$candidate/present" ] && [ "$(head -c 64 "$candidate/present" 2>/dev/null)" = 0 ]; then
                continue
            fi
            if [ "$candidate" = "$supplies/battery" ]; then
                for name in $$fieldNames; do
                    [ -r "$candidate/$name" ] || continue
                    supply=$candidate
                    break 2
                done
                continue
            fi
            if [ ! -r "$candidate/voter_status" ]; then
                [ -r "$candidate/status" ] && [ -r "$candidate/capacity" ] || continue
            fi
            if [ -n "$supply" ]; then
                supply=
                break
            fi
            supply=$candidate
        done
    """.trimIndent()

    val snapshot: String = $$"""
        printf 'GCM_SNAPSHOT/1\n'; id -u; printf '@gcm:clock\n'; date +%s
        $$selectBattery
        for name in $$fieldNames; do
            printf '@gcm:%s\n' "$name"
            if [ -n "$supply" ] && [ -r "$supply/$name" ]; then
                head -c 32768 "$supply/$name" 2>/dev/null
            else
                printf 'UNAVAILABLE'
            fi
            printf '\n'
        done
        printf 'GCM_END\n'
    """.trimIndent()

    // 電池に紐付いたノードを優先し、候補が複数の経路で見えても一つの表だけを読む。
    private val selectCatalog = $$"""
        node=
        select_node() {
            for candidate in "$@"; do
                [ -d "$candidate" ] || continue
                if [ -f "$candidate/status" ]; then
                    case "$(tr -d '\000' < "$candidate/status")" in ok|okay) ;; *) continue ;; esac
                fi
                for marker in "$candidate"/battery,*; do
                    [ -f "$marker" ] || continue
                    node=$candidate
                    return
                done
            done
        }
        if [ -n "$supply" ]; then
            select_node "$supply/device/of_node" "$supply/of_node"
        fi
        for base in /sys/firmware/devicetree/base /proc/device-tree; do
            [ -z "$node" ] || break
            [ -d "$base" ] || continue
            select_node "$base/samsung_mobile_device/battery" "$base/battery" "$base"/battery@* \
                "$base/sec-battery" "$base/sec_battery" "$base"/*/battery "$base"/*/battery@* \
                "$base"/*/sec-battery "$base"/*/sec_battery "$base"/*/samsung_mobile_device/battery
        done
    """.trimIndent()

    // ファイル長と読み取り結果を両方返す。上限を超えた場合も先頭部分だけを採用しない。
    val catalog: String = $$"""
        printf 'GCM_CATALOG/2\n'; id -u
        $$selectBattery
        $$selectCatalog
        if [ -n "$node" ]; then
            for p in "$node"/*; do
                [ -f "$p" ] || continue
                name=${p##*/}
                case "$name" in *[!a-zA-Z0-9_,.-]*) continue;; esac
                printf '@gcm:%s\n' "$name"
                if ! size=$(stat -c %s "$p" 2>/dev/null); then
                    printf '@error\n'
                elif [ "$size" -gt $${PropertyParser.MAX_BYTES} ]; then
                    printf '@overflow\n'
                elif od -An -v -tx1 -N $${PropertyParser.MAX_BYTES + 1} "$p" 2>/dev/null; then
                    printf '\n@ok:%s\n' "$size"
                else
                    printf '\n@error\n'
                fi
            done
        fi
        printf 'GCM_END\n'
    """.trimIndent()
}
