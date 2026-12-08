package slothstream.server.remote

/**
 * A text box that searches on the TV as you type. The phone keyboard's own mic button dictates into it, so voice
 * search needs nothing on the box. Typing is sent 300 ms after it pauses; Enter sends at once and closes the keyboard.
 */
internal val REMOTE_PAGE = """
<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>SlothStream remote</title>
<style>
  body { font: 18px system-ui, sans-serif; margin: 0; padding: 1.5rem 1rem; background: #1F2E25; color: #F2EBDD; }
  h1 { font-size: 1.25rem; margin: 0 0 1rem; }
  form { display: flex; gap: .5rem; }
  input { flex: 1; min-width: 0; padding: .8rem 1rem; font: inherit; color: inherit; background: #2B3B31;
          border: 2px solid #2B3B31; border-radius: 10px; }
  input:focus { outline: none; border-color: #E0B45E; }
  button { padding: .8rem 1rem; font: inherit; color: #F2EBDD; background: #2B3B31; border: 0; border-radius: 10px; }
  p { color: #A9B5A0; font-size: .9rem; }
</style></head><body>
<h1>Search on the TV</h1>
<form id="form">
  <input id="query" type="search" autofocus autocomplete="off" autocapitalize="off" enterkeyhint="search"
         placeholder="Title" aria-label="Title">
  <button id="clear" type="button">Clear</button>
</form>
<p>Type, or tap the microphone on your keyboard to say a title. Results appear on the TV as you go.</p>
<script>
  const query = document.getElementById("query");
  let timer;
  const send = () => fetch("/remote/query", { method: "POST", headers: { "Content-Type": "text/plain" }, body: query.value });
  query.addEventListener("input", () => { clearTimeout(timer); timer = setTimeout(send, 300); });
  document.getElementById("form").addEventListener("submit", (event) => {
    event.preventDefault(); clearTimeout(timer); send(); query.blur();
  });
  document.getElementById("clear").addEventListener("click", () => { query.value = ""; send(); query.focus(); });
</script>
</body></html>
""".trimIndent()
