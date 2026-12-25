# Sona phone test checklist

Use this on each phone before you give Sona to anyone. Write the result next to each line.
Take a screenshot of the self-test screen first: **Settings → Self-test**.

Phone model: ______________  Android version: ______________

## 1. First run
- [ ] APK installs (allow "install unknown apps" when Android asks)
- [ ] Sona opens, the orb moves, no crash
- [ ] First start shows the short onboarding pages before the permission ask
- [ ] Settings opens and closes

## 2. Permissions
- [ ] Microphone, Camera, Phone, Contacts: tap Allow for each
- [ ] Location: tap Allow (needed for "where am i")
- [ ] After each Allow, the row changes to "On"

## 3. Voice
- [ ] "Play test sound" speaks the sentence out loud
- [ ] Tap "Talk to Sona", say "what time is it", it answers
- [ ] Say "open camera", the camera app opens (no camera permission needed for this)
- [ ] Say "where am i", Sona reads your location or opens location settings
- [ ] Type "date", "battery", "flashlight on", "flashlight off", "volume up", "volume down"
- [ ] Type "12 + 8", "15% of 200", "square root of 81" → 20, 30, 9
- [ ] Say "good night", you hear the routine reply
- [ ] If the phone has Hindi voice, switch Hindi on in Settings and try again

## 4. Calls (the risky part)
- [ ] Say "call <exact contact name>" (for example "call Ritam"): Sona dials directly, no "yes" step
- [ ] Say "call <first few letters of a contact>": Sona reads the choices and waits; say "first" or "cancel"
- [ ] If one name has two saved numbers, Sona lists both with the last 4 digits and asks first
- [ ] Say a misheard name (for example "call Pritham" when only Ritam fits): Sona asks "Did you mean ...?". Say "yes" or "cancel"
- [ ] Say "call Ritam", then say "call him" after Sona replies: Sona calls the same person
- [ ] Ask someone to call you. Say "reject the call" while it rings. Does it stop?
- [ ] Say "answer the call" during a ring. Does it pick up?
- [ ] Turn on **Reject unknown callers**, then **Call screening role**. Call from a number not in contacts. Does it block?
- [ ] Say "block 9876", then check **Settings → Blocked numbers**
- [ ] Say "unblock all" and check again

## 5. Brain (BytePlus ModelArk)
- [ ] Settings shows "AI service: BytePlus ModelArk" and no Gemini or Grok picker
- [ ] With no key, type "open camera", "where am i", "battery", "12 + 8": no "model key" reply
- [ ] With no key, ask "who was Akbar": Sona says "Add a model key in Settings to answer questions."
- [ ] Put a BytePlus ModelArk key in Settings → Model key, tap "Ask the model" in self-test: it shows a reply
- [ ] Ask "who won the world cup", you get a real answer
- [ ] Turn the phone to flight mode, ask again: you get a clear error, not a freeze

## 6. Calls to the licence server (only if you set one)
- [ ] Put the server address in **Settings → Licence server**
- [ ] "Ask the model" shows "Server works" or a clear error

## 7. Reminders
- [ ] Say "remind me in 1 minute to test": Sona reads it back and a notification shows after 1 minute
- [ ] Say "remind me at 7 to take medicine": Sona asks morning or evening; answer "evening" and it reads the time back
- [ ] Say "my reminders": Sona reads the list with numbers
- [ ] Say "delete reminder 1": Sona asks to confirm, then deletes after "yes". Say "no" to keep it
- [ ] Say "change reminder 1 to 8 pm": Sona reads the new time back
- [ ] Say "change reminder 1 message to buy milk": Sona changes the text
- [ ] Settings → Reminders: the reminder is listed; edit the text and time, then delete it
- [ ] Set a reminder for 2 minutes ahead, restart the phone, wait: the reminder still shows

## 8. Wake word ("Hey Sona")
- [ ] Settings → Hey Sona wake word is on; microphone is allowed, **Display over other apps** is on for Sona, and Battery optimisation is off for Sona (Settings shows both rows and buttons)
- [ ] With "Display over other apps" off, say "Hey Sona" with the screen off: you get the clear blocked notification, not silence
- [ ] With "Display over other apps" on, "call <exact contact>" from the screen-off wake flow opens the dialer
- [ ] With the screen on, say "Hey Sona": Sona opens and listens (on-device keyword spotter, no internet needed)
- [ ] Say just "Sona": Sona opens and listens
- [ ] Say similar words ("so na", "sonar", "hey sona" on a video): note any false wakes and the battery use
- [ ] Lock the screen, say "Hey Sona": screen turns on, Sona shows over the lock screen, and listens
- [ ] After a command, Sona listens again for "Hey Sona"
- [ ] A fully powered-off phone cannot wake; some phones block background microphone or screen start

## 8b. Default assistant
- [ ] Settings → **Default assistant → Turn on**: Android asks to make Sona the default assistant. Accept it.
- [ ] Long-press the home button (or use the assistant gesture): Sona opens and listens
- [ ] Lock the phone, then long-press the home button: Sona opens on the lock card. Unlock the phone: Sona listens
- [ ] Self-test → Phone → **Default assistant** shows On

## 8c. Audio focus, Bluetooth, barge-in
- [ ] Play music in another app, say "what time is it": the music pauses or lowers while Sona speaks, then comes back
- [ ] Start a phone call while Sona speaks: Sona stops speaking
- [ ] Connect a Bluetooth headset: talk to Sona and hear the reply in the headset
- [ ] Disconnect the headset: sound goes back to the phone
- [ ] With **Speak answers** on, ask a long question. While Sona speaks, tap **Stop and talk**: Sona stops and listens
- [ ] With **Hey Sona** on, while Sona speaks, say "Hey Sona": Sona stops speaking and listens
- [ ] Note any false barge-in wakes from Sona's own voice

## 8d. Lock screen privacy
- [ ] Set a PIN, pattern or password. Ask Sona a question, then lock the phone: the notification or Sona card shows no chat
- [ ] Open Sona from the lock screen (default assistant or notification): only the lock card shows, with no chat, settings or input
- [ ] Set a reminder for 1 minute ahead, lock the phone: the lock screen shows "Sona reminder" and "Unlock your phone to see your reminder." with no reminder text
- [ ] Unlock the phone: the chat and settings come back
- [ ] With no secure lock (swipe only): Sona works normally
- [ ] Lock the phone while Sona speaks: the voice stops

## 8e. Restart
- [ ] Turn **Hey Sona** on, restart the phone: on Android 10 and older it turns on by itself; on Android 11 and newer a notification says **Turn Hey Sona back on**. Tap it and check that "Hey Sona" works again

## 9. Agent brain (Phase 3)
- [ ] Say "call <name>": Sona asks "Call <name>? Say yes or cancel." Say yes to call. Try again and tap **Cancel**: nothing happens
- [ ] Say "call <name>" when two contacts share the name: Sona asks which contact first, then asks once to call the chosen one. No second question after yes
- [ ] Say "message <name> I am late": Sona asks to confirm, then opens that WhatsApp chat with the text typed in. Sona never sends it; you tap send
- [ ] Say "message Mum I am late and set an alarm for 6": Sona shows one question that lists both actions. Say yes: the chat opens and the alarm is set. Try again and say cancel: neither happens
- [ ] Say "spent 250 on lunch": Sona asks to confirm first. Say yes and check the expense is logged
- [ ] Say "block 9876": Sona asks first. Say cancel: the number is not blocked
- [ ] Say "silent": Sona asks first. Say yes
- [ ] Say "delete reminder 1": Sona still asks first (as before)
- [ ] Say "pay my electricity bill": Sona must not pay or open a payment screen. It should say it cannot do that or ask a question
- [ ] With a model key or licence server: try a request that is not a fixed phrase and check that Sona either asks yes/cancel before acting or says it cannot do that
- [ ] Check that **Yes** and **Cancel** buttons appear on screen while a question waits, and that both work
- [ ] Lock the phone while a question waits: the question is gone after unlock (private data is hidden)
- [ ] Text from notifications, messages and web pages as data is only tested in JVM tests; Sona does not read notifications yet (Phase 4)

## 10. Battery
- [ ] Use Sona normally for one day, check the battery screen: is Sona in the top 5?

## When something fails
Tap **Share report** in the self-test screen and send me that text, plus a note of what you said and what happened.

## 10. More abilities (Phase 4)
- [ ] Say "add event dentist tomorrow at 5 pm": Sona asks "Add "Dentist" to your calendar at 5:00 PM tomorrow? Say yes or cancel." Say yes: the calendar opens with the event filled in. Tap cancel on a second try: nothing opens
- [ ] Say "what is on my calendar tomorrow" (allow Calendar first): Sona reads the events or says "You have no events tomorrow."
- [ ] Say "take a selfie", "record a video", "take a photo": the camera opens in the right mode
- [ ] Say "pause music" while a song plays: the song pauses. "next song", "previous track", "stop music" work too
- [ ] Say "brightness down" and "set brightness to 60%" (allow Modify system settings first): the screen changes. With no access, Sona opens the settings screen and says why
- [ ] Say "send sms to <name> I am late": Sona finds the contact, asks once, then opens the compose screen with the text typed in. Sona never taps send
- [ ] Allow Notification access in the Permission dashboard. Send yourself a message, then say "read my notifications": Sona lists it
- [ ] Say "reply to <name> saying got it": Sona asks yes or cancel, then the reply goes through the notification's reply button. A notification with no reply button gets a clear "no reply button" message
- [ ] Say "when I say party mode do silent and flashlight off": Sona asks to save it. Say "party mode": the routine runs. "my routines" lists it. "delete routine party mode" asks first
- [ ] Say "look up capital of France": Sona answers and names the source. Turn off internet: Sona says it cannot reach the web
- [ ] With a model key, say "translate good morning to Hindi": Sona speaks the translation. Without a key: Sona says a key is needed
- [ ] Turn on local-only mode (Settings → Local-only mode). Say "read my notifications", "reply to <name> saying got it", "look up capital of France" and "translate good morning to Hindi": each gets a clear local-only message. The reply command asks no yes/cancel question and shows no notification text. Turn local-only off: they work again
- [ ] Lock the phone while a reply question waits: the question is gone after unlock

## 11. Screen control (direct build only, Phase 5)
- [ ] Install `Sona-direct-debug.apk`. Settings shows "Screen control (direct build)", off by default
- [ ] Turn it on, open Accessibility settings, allow Sona. In the play build, there is no Screen control row and no Accessibility service
- [ ] Open a simple app and say "tap <visible button>": Sona asks "Tap <button>. Say yes or cancel." Say yes: the button is tapped. Say cancel: nothing happens
- [ ] Say "scroll down", "scroll up", "go back", "go home": each asks first, then acts
- [ ] While acting, a "Sona is using screen control" notice with a Stop button shows. Tap Stop: the notice goes away
- [ ] Open a banking app or a screen with OTP, PIN or payment words, then say "tap <button>": Sona refuses and does not tap
- [ ] The local action log grows in the self-test report ("action log lines"). It never leaves the phone

## 12. Permission dashboard, history, large text
- [ ] Settings → Permission dashboard shows each permission with a plain reason and an Allow button, plus special access rows (Display over other apps, Battery optimisation, Notification access, Modify system settings)
- [ ] Refuse a permission: other commands still work
- [ ] Ask a question, close and reopen the app: the last chat lines come back. Say or tap "Forget this chat": the chat clears and stays cleared after a restart
- [ ] Settings → Large text: chat and buttons get bigger at once. Turn it off: text goes back
