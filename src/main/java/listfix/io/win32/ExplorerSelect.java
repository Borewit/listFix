package listfix.io.win32;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;

import java.nio.file.Path;

/**
 * Opens the folder of a file in Windows Explorer and selects the file, using the Windows Shell API.
 * Unlike {@code explorer.exe /select}, this also selects the file the first time Explorer shows a folder.
 */
public final class ExplorerSelect
{
  private static final int COINIT_APARTMENTTHREADED = 0x2;
  private static final int S_OK = 0;
  private static final int S_FALSE = 1;

  private ExplorerSelect()
  {
  }

  /**
   * Opens the folder containing the given file in Explorer, and selects the file.
   * Only call this on Windows.
   *
   * @param path File to select
   * @return The HRESULT of the Shell API call, 0 (S_OK) on success
   */
  public static int select(Path path)
  {
    int hr = Ole32.INSTANCE.CoInitializeEx(null, COINIT_APARTMENTTHREADED);
    boolean comInitialized = hr == S_OK || hr == S_FALSE;
    try
    {
      PointerByReference pidl = new PointerByReference();
      hr = Shell32.INSTANCE.SHParseDisplayName(new WString(path.toAbsolutePath().toString()), null, pidl, 0, new IntByReference());
      if (hr != S_OK)
      {
        return hr;
      }
      try
      {
        // With no child items, the folder of the given item is opened and the item is selected.
        return Shell32.INSTANCE.SHOpenFolderAndSelectItems(pidl.getValue(), 0, null, 0);
      }
      finally
      {
        Ole32.INSTANCE.CoTaskMemFree(pidl.getValue());
      }
    }
    finally
    {
      if (comInitialized)
      {
        Ole32.INSTANCE.CoUninitialize();
      }
    }
  }

  interface Shell32 extends StdCallLibrary
  {
    Shell32 INSTANCE = Native.load("shell32", Shell32.class);

    int SHParseDisplayName(WString name, Pointer bindContext, PointerByReference pidl, int sfgaoIn, IntByReference sfgaoOut);

    int SHOpenFolderAndSelectItems(Pointer pidlFolder, int cidl, Pointer apidl, int flags);
  }

  interface Ole32 extends StdCallLibrary
  {
    Ole32 INSTANCE = Native.load("ole32", Ole32.class);

    int CoInitializeEx(Pointer reserved, int coInit);

    void CoUninitialize();

    void CoTaskMemFree(Pointer pv);
  }
}
