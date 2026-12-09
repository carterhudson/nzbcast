-- Track language codes (ISO 639-1 and -2) as viewers know them; unknown codes show as they are.
local NAMES = {
    ar = "Arabic", ara = "Arabic",
    zh = "Chinese", chi = "Chinese", zho = "Chinese",
    nl = "Dutch", dut = "Dutch", nld = "Dutch",
    en = "English", eng = "English",
    fr = "French", fre = "French", fra = "French",
    de = "German", ger = "German", deu = "German",
    hi = "Hindi", hin = "Hindi",
    it = "Italian", ita = "Italian",
    ja = "Japanese", jpn = "Japanese",
    ko = "Korean", kor = "Korean",
    pl = "Polish", pol = "Polish",
    pt = "Portuguese", por = "Portuguese",
    ru = "Russian", rus = "Russian",
    es = "Spanish", spa = "Spanish",
    sv = "Swedish", swe = "Swedish",
    tr = "Turkish", tur = "Turkish",
}

local M = {}

function M.name(code)
    if not code or code == "" or code == "und" then
        return "Unknown"
    end
    return NAMES[code:lower()] or code
end

return M
