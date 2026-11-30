package com.limelight.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import android.util.LruCache;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Images are copied into app-private storage; no long-lived document grant is needed. */
public final class ThorImageStore {
    private static final int MAX_INPUT=16*1024*1024;
    private static final LruCache<String,Bitmap> CACHE=new LruCache<String,Bitmap>(8*1024*1024){protected int sizeOf(String key,Bitmap b){return b.getAllocationByteCount();}};
    private static File directory(Context c){File d=new File(c.getFilesDir(),"thor-hotkey-images");if(!d.isDirectory())d.mkdirs();return d;}
    static Bitmap load(Context c,String id){
        if(!id.matches("[a-f0-9]{64}\\.png"))return null;String path=new File(directory(c),id).getAbsolutePath();Bitmap cached=CACHE.get(path);if(cached!=null&&!cached.isRecycled())return cached;
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(path,bounds);if(bounds.outWidth<1||bounds.outHeight<1||bounds.outWidth>256||bounds.outHeight>256)return null;
        Bitmap image=BitmapFactory.decodeFile(path);if(image!=null)CACHE.put(path,image);return image;
    }
    static String saveCrop(Context c,Bitmap source,RectF normalized) throws IOException {
        if(source==null||source.isRecycled())throw new IOException("Image unavailable");
        int l=Math.max(0,Math.min(source.getWidth()-1,(int)Math.floor(normalized.left*source.getWidth()))),t=Math.max(0,Math.min(source.getHeight()-1,(int)Math.floor(normalized.top*source.getHeight())));
        int r=Math.max(l+1,Math.min(source.getWidth(),(int)Math.ceil(normalized.right*source.getWidth()))),b=Math.max(t+1,Math.min(source.getHeight(),(int)Math.ceil(normalized.bottom*source.getHeight())));
        Bitmap crop=Bitmap.createBitmap(source,l,t,r-l,b-t);float ratio=Math.min(1f,256f/Math.max(crop.getWidth(),crop.getHeight()));Bitmap thumb=Bitmap.createScaledBitmap(crop,Math.max(1,Math.round(crop.getWidth()*ratio)),Math.max(1,Math.round(crop.getHeight()*ratio)),true);
        ByteArrayOutputStream data=new ByteArrayOutputStream();if(!thumb.compress(Bitmap.CompressFormat.PNG,100,data))throw new IOException("Could not save image");byte[] bytes=data.toByteArray();
        String id = imageId(bytes);
        File target = storeThumbnail(c, id, bytes);
        CACHE.put(target.getAbsolutePath(),thumb);return id;
    }

    static byte[] readThumbnail(Context context, String id) throws IOException {
        if (!id.matches("[a-f0-9]{64}\\.png")) throw new IOException("Invalid thumbnail name");
        try (InputStream input = new java.io.FileInputStream(new File(directory(context), id))) {
            return ThorHotkeyBackup.readBytes(input, ThorHotkeyBackup.MAX_IMAGE_BYTES);
        }
    }

    static void validateThumbnail(String id, byte[] bytes) throws IOException {
        if (!imageId(bytes).equals(id)) throw new IOException("Invalid thumbnail checksum");
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        if (bounds.outWidth < 1 || bounds.outHeight < 1 || bounds.outWidth > 256 ||
                bounds.outHeight > 256 || !"image/png".equals(bounds.outMimeType)) {
            throw new IOException("Invalid thumbnail");
        }
    }

    private static String imageId(byte[] bytes) throws IOException {
        StringBuilder hash = new StringBuilder();
        try {
            for (byte value : MessageDigest.getInstance("SHA-256").digest(bytes)) {
                hash.append(String.format(java.util.Locale.ROOT, "%02x", value & 255));
            }
        } catch (NoSuchAlgorithmException impossible) {
            throw new IOException(impossible);
        }
        return hash + ".png";
    }

    static File storeThumbnail(Context context, String id, byte[] bytes) throws IOException {
        File target = new File(directory(context), id);
        if (target.isFile()) return target;
        File temp = File.createTempFile("icon-", ".tmp", directory(context));
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(bytes);
            }
            if (!temp.renameTo(target) && !target.isFile()) throw new IOException("Could not store image");
        } finally {
            temp.delete();
        }
        return target;
    }
    public static Bitmap importImage(Context c,Uri uri) throws IOException {
        if(uri==null||!("content".equals(uri.getScheme())||"file".equals(uri.getScheme())))throw new IOException("Choose an image file");
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        try(InputStream in=c.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("File unavailable");byte[] buffer=new byte[16384];int n;while((n=in.read(buffer))!=-1){if(output.size()+n>MAX_INPUT)throw new IOException("Choose an image under 16 MB");output.write(buffer,0,n);}}
        byte[] bytes=output.toByteArray();BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
        if(bounds.outWidth<1||bounds.outHeight<1||bounds.outWidth>65535||bounds.outHeight>65535)throw new IOException("Unsupported image");
        Bitmap result;
        if(Build.VERSION.SDK_INT>=28){result=ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes)),(decoder,info,src)->{int w=info.getSize().getWidth(),h=info.getSize().getHeight();float factor=Math.min(1f,1024f/Math.max(w,h));decoder.setTargetSize(Math.max(1,Math.round(w*factor)),Math.max(1,Math.round(h*factor)));decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);});}
        else{BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=1;while(Math.max(bounds.outWidth,bounds.outHeight)/options.inSampleSize>1024)options.inSampleSize*=2;result=BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);}
        if(result==null)throw new IOException("Unsupported image");return result;
    }
}
