import { describe, expect, it } from "vitest";
import { centsToDecimal, csvCell, toCsv } from "./csv";

describe("csv", () => {
  it("neutralises spreadsheet formulas from untrusted names", () => {
    expect(csvCell('=HYPERLINK("http://x")')).toBe('"\'=HYPERLINK(""http://x"")"');
    expect(csvCell("+1")).toBe("'+1");
    expect(csvCell("@sum")).toBe("'@sum");
    expect(csvCell("-2")).toBe("'-2");
  });
  it("quotes commas and newlines", () => {
    expect(toCsv([["a,b", "c\nd"]])).toBe('"a,b","c\nd"');
  });
  it("formats cents without floats", () => {
    expect(centsToDecimal(14837)).toBe("148.37");
    expect(centsToDecimal(5)).toBe("0.05");
    expect(centsToDecimal(0)).toBe("0.00");
  });
});
