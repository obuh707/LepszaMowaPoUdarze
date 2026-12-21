package pl.lepszamowa.desktop

import pl.treningwymowy.app.ServerSync
import java.awt.Component
import java.awt.Dialog
import java.awt.Dimension
import javax.swing.BorderFactory
import javax.swing.BoxLayout
import javax.swing.JCheckBox
import javax.swing.JDialog
import javax.swing.JPanel
import javax.swing.JTextField
import javax.swing.SwingUtilities

/** Ustawienia wysyłania wyników na serwer „Lepsza Mowa – serwer” (przycisk na ekranie startowym). */
object SyncDialogDesktop {

    fun show(owner: Component) {
        val dlg = JDialog(SwingUtilities.getWindowAncestor(owner), "Wysyłanie wyników na serwer", Dialog.ModalityType.APPLICATION_MODAL)
        val col = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = BorderFactory.createEmptyBorder(18, 22, 18, 22)
            background = Palette.bg
        }
        fun field(v: String) = JTextField(v, 28).apply {
            font = Fonts.plain(16); alignmentX = Component.LEFT_ALIGNMENT
            maximumSize = Dimension(520, preferredSize.height)
        }
        col.add(wrapLabel("Wyniki ćwiczeń mogą trafiać na komputer z programem „Lepsza Mowa – serwer” " +
            "(np. u logopedy albo na innym komputerze w domu). Adres i klucz pokazuje okno tego programu.", 15, width = 520))
        col.add(gap(10))
        val on = JCheckBox("Wysyłaj wyniki po każdym ćwiczeniu", ServerSync.isOn(App)).apply {
            font = Fonts.plain(16); isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT
        }
        col.add(on)
        col.add(gap(8))
        col.add(wrapLabel("Adres serwera (np. 192.168.1.10:8765; na tym samym komputerze: localhost)", 14))
        val addr = field(ServerSync.address(App)); col.add(addr)
        col.add(gap(8))
        col.add(wrapLabel("Klucz dostępu", 14))
        val key = field(ServerSync.key(App)); col.add(key)
        col.add(gap(8))
        col.add(wrapLabel("Imię lub nazwa (tak będziesz widoczny na serwerze)", 14))
        val name = field(ServerSync.name(App)); col.add(name)
        col.add(gap(10))
        val status = wrapLabel(ServerSync.status(App), 14, Palette.textSecondary, width = 520)
        col.add(status)
        col.add(gap(12))

        fun async(msg: String, work: () -> String) {
            status.setHtml(msg, 520)
            Thread { val r = work(); App.ui { status.setHtml(r, 520); dlg.pack() } }.apply { isDaemon = true }.start()
        }
        col.add(row(
            RoundButton("Zapisz i wyślij", primary = true).apply { addActionListener {
                if (on.isSelected && addr.text.isBlank()) { status.setHtml("Wpisz adres serwera.", 520); return@addActionListener }
                ServerSync.save(App, on.isSelected, addr.text, name.text, key.text)
                if (!on.isSelected) status.setHtml("Wysyłanie wyłączone.", 520)
                else async("Wysyłam…") { ServerSync.sync(App) }
            } },
            RoundButton("Sprawdź połączenie").apply { addActionListener {
                val a = addr.text; val k = key.text
                async("Sprawdzam…") { ServerSync.test(a, k) }
            } },
            RoundButton("Zamknij").apply { addActionListener { dlg.dispose() } }
        ))
        dlg.contentPane = col
        dlg.pack()
        dlg.setLocationRelativeTo(owner)
        dlg.isVisible = true
    }
}
