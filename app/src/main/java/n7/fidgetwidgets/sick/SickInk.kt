package n7.fidgetwidgets.sick

/** The colour «Укачало» throws up in (asked for in the form, 02.12.2026): where the light falls, the body, the deep side, the bits in it. */
class SickInk(val name: String, val light: Int, val top: Int, val deep: Int, val chunk: Int) {
    companion object {
        val ALL = listOf(
            SickInk("Зелёная", 0xFFF2FFC2.toInt(), 0xFFB9D85A.toInt(), 0xFF55801A.toInt(), 0x80A06E1A.toInt()),
            SickInk("Розовая", 0xFFFFE3F0.toInt(), 0xFFFF8FC0.toInt(), 0xFFB0246E.toInt(), 0x80FFE08A.toInt()),
            SickInk("Синяя", 0xFFD8F6FF.toInt(), 0xFF5CC8F2.toInt(), 0xFF12568F.toInt(), 0x80F4F4F5.toInt()),
            SickInk("Глитч", 0xFFF0D9FF.toInt(), 0xFFC873FF.toInt(), 0xFF5A14A8.toInt(), 0x807CFF8A.toInt()),
        )
    }
}
