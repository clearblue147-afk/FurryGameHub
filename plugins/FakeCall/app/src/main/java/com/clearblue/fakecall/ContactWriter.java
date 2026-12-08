package com.clearblue.fakecall;

import android.Manifest;
import android.content.ContentProviderOperation;
import android.content.Context;
import android.content.OperationApplicationException;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.RemoteException;
import android.provider.ContactsContract;

import java.util.ArrayList;

/**
 * 把一个号码写进系统通讯录，让系统电话界面按联系人显示名称。
 *
 * 这是“留下通话痕迹”的路线：U 乐这类工具会在电话本里新增一条记录，系统电话随后按联系人解析。
 * 只写名称和号码，不写官方头像；官方图标仍由系统自己的号码识别库决定，插件不伪造。
 */
public final class ContactWriter {

    private ContactWriter() {}

    public static boolean canWrite(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED
                && c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** 已存在同名号码就不重复写；返回 true 表示通讯录里现在有这条记录。 */
    public static boolean ensure(Context c, String number, String displayName) {
        if (!canWrite(c) || number == null || number.trim().length() == 0
                || displayName == null || displayName.trim().length() == 0) {
            return false;
        }
        String num = number.trim();
        String name = displayName.trim();
        if (exists(c, num)) return true;
        ArrayList<ContentProviderOperation> ops = new ArrayList<ContentProviderOperation>();
        ops.add(ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                .build());
        ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                .withValue(ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name)
                .build());
        ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                .withValue(ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, num)
                .withValue(ContactsContract.CommonDataKinds.Phone.TYPE,
                        ContactsContract.CommonDataKinds.Phone.TYPE_OTHER)
                .build());
        try {
            c.getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean exists(Context c, String number) {
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(
                    android.net.Uri.withAppendedPath(
                            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                            android.net.Uri.encode(number)),
                    new String[]{ContactsContract.PhoneLookup._ID},
                    null, null, null);
            return cur != null && cur.moveToFirst();
        } catch (Throwable ignored) {
            return false;
        } finally {
            try { if (cur != null) cur.close(); } catch (Throwable ignored) {}
        }
    }
}
