package app.achievementtracker.core;

import java.util.List;

/** What the sync needs from a Google Sheet: the Sheets API (service account) or the sheet's own Apps Script link. */
public interface SheetBackend {
    List<SheetsClient.Tab> tabs() throws ApiException;

    /** Everything on a tab as rows of values (dates as serial numbers). Rows may be shorter than the header. */
    List<List<Object>> read(String tab) throws ApiException;

    void write(List<SheetsClient.Write> writes) throws ApiException;

    void addRows(SheetsClient.Tab tab, int count) throws ApiException;
}
