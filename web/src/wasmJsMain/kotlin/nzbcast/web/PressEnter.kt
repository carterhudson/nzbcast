package nzbcast.web

/**
 * Compose clickables treat Enter on the focused item as a click, so a synthetic Enter is a select. Compose reads keys
 * from its canvas, so the canvas takes focus first.
 */
fun pressEnter(): Unit = js(
    """{
    const host = Array.from(document.querySelectorAll('*'))
        .find(element => element.shadowRoot && element.shadowRoot.querySelector('canvas'));
    const canvas = host && host.shadowRoot.querySelector('canvas');
    if (!canvas) return;
    canvas.focus();
    for (const type of ['keydown', 'keyup']) {
        const init = { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true, composed: true };
        canvas.dispatchEvent(new KeyboardEvent(type, init));
    }
    }""",
)
