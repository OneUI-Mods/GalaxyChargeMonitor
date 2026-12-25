package dev.ryuya.galaxycharge

/** 読み取り専用の固定コマンドだけを使い、画面入力や端末の出力をコマンドに埋め込まない。 */
internal object ReadCommands {
    val fields =
        listOf(
            "status",
            "health",
            "capacity",
            "temp",
            "lrp",
            "voltage_now",
            "voltage_avg",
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
        )
    private val fieldName = Regex("[a-z0-9_]+")
    val snapshot: String = buildString {
        append("printf 'GCM_SNAPSHOT/1\\n'; id -u; printf '@gcm:clock\\n'; date +%s; ")
        for (name in fields) {
            require(fieldName.matches(name))
            append("printf '@gcm:$name\\n'; ")
            append("if [ -r /sys/class/power_supply/battery/$name ]; then ")
            append("head -c 32768 /sys/class/power_supply/battery/$name 2>/dev/null; ")
            append("else printf 'UNAVAILABLE'; fi; printf '\\n'; ")
        }
        append("printf 'GCM_END\\n'")
    }
    // ファイル長と読み取り結果を両方返す。上限を超えた場合も先頭部分だけを採用しない。
    val catalog: String =
        """
        printf 'GCM_CATALOG/2\n'; id -u;
        for p in /sys/firmware/devicetree/base/samsung_mobile_device/battery/*; do
            [ -f "${'$'}p" ] || continue;
            name=${'$'}{p##*/};
            case "${'$'}name" in *[!a-zA-Z0-9_,.-]*) continue;; esac;
            printf '@gcm:%s\n' "${'$'}name";
            if ! size=$(stat -c %s "${'$'}p" 2>/dev/null); then
                printf '@error\n';
            elif [ "${'$'}size" -gt ${PropertyParser.MAX_BYTES} ]; then
                printf '@overflow\n';
            elif od -An -v -tx1 -N ${PropertyParser.MAX_BYTES + 1} "${'$'}p" 2>/dev/null; then
                printf '\n@ok:%s\n' "${'$'}size";
            else
                printf '\n@error\n';
            fi;
        done;
        printf 'GCM_END\n'
        """
            .trimIndent()
}
