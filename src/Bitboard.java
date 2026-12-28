public class Bitboard
{
    public static final int up=0, down =1,left=2,right=3,upLeft=4, upRight=5,downLeft=6,downRight=7;
    private static final int[] directionRow={-1,1,0,0,-1,-1,1,1};
    private static final int[] directionColumn = {0,0,-1,1,-1,1,-1,1};
    public static final boolean[] towardSmaller={true,false,true,false,true,true,false,false};
    public static final long[][] rays =new long[8][64];
    public static final long[] horsyAttack = new long[64];
    public static final long[] kingAttack=new long[64];
    public static final long[][] pawnAttacks=new long[2][64];
    public static final int[][] directionBetween = new int[64][64];
    public static final long[] straightLines=new long[64];
    public static final long[] diagonalLines=new long[64];
    static
    {
        int[] knightRow = {-2,-2,-1,-1,1,1,2,2};
        int[] knightColumn = {-1,1,-2,2,-2,2,-1,1};
        for(int square=0;square<64;square++)
        {
            int row=square/8;
            int column = square%8;
            for(int i=0;i<8;i++)
            {
                int jumpRow=row+knightRow[i];
                int jumpColumn = column+knightColumn[i];
                if(jumpRow>=0&&jumpRow<=7&&jumpColumn>=0&&jumpColumn<=7)
                {
                    horsyAttack[square]|=1L<<(jumpRow*8+jumpColumn);
                }
                int stepRow=row+directionRow[i];
                int stepColumn = column+directionColumn[i];
                if(stepRow>=0&&stepRow<=7&&stepColumn>=0&&stepColumn<=7)
                {
                    kingAttack[square]|=1L<<(stepRow*8+stepColumn);
                }
            }
            for(int captureColumn=column-1;captureColumn<=column+1;captureColumn+=2)
            {
                if(captureColumn<0||captureColumn>7)
                {
                    continue;
                }
                if(row>0)
                {
                    pawnAttacks[0][square]|=1L<<((row-1)*8+captureColumn);
                }
                if(row<7)
                {
                    pawnAttacks[1][square]|=1L<<((row+1)*8+captureColumn);
                }
            }
            java.util.Arrays.fill(directionBetween[square],-1);
            for(int direction=0;direction<8;direction++)
            {
                int slideRow=row+directionRow[direction];
                int slideColumn=column+directionColumn[direction];
                while(slideRow>=0&&slideRow<=7&&slideColumn>=0&&slideColumn<=7)
                {
                    int changedSquare=slideRow*8+slideColumn;
                    rays[direction][square]|=1L<<changedSquare;
                    directionBetween[square][changedSquare]=direction;
                    slideRow+=directionRow[direction];
                    slideColumn+=directionColumn[direction];
                }
                if(direction<4)
                {
                    straightLines[square]|=rays[direction][square];
                }
                else
                {
                    diagonalLines[square]|=rays[direction][square];
                }
            }
        }
    }
    public static long between(int kingSquare,int sliderSquare)
    {
        long[] ray = rays[directionBetween[kingSquare][sliderSquare]];
        return (ray[kingSquare]^ray[sliderSquare])&~(1L<<sliderSquare);
    }
    public static int firstBlocker(int direction,long blockers)
    {
        if(towardSmaller[direction])
        {
            return 63-Long.numberOfLeadingZeros(blockers);
        }
        return Long.numberOfTrailingZeros(blockers);
    }
    public static long rayAttack(int direction,int square,long occupied)
    {
        long ray = rays[direction][square];
        long blockers=ray&occupied;
        if(blockers!=0)
        {
            ray^=rays[direction][firstBlocker(direction,blockers)];
        }
        return ray;
    }
    public static long rookAttack(int square,long occupied)
    {
        return rayAttack(up,square,occupied)|rayAttack(down,square,occupied)|rayAttack(left,square,occupied)|rayAttack(right,square,occupied);
    }
    public static long bishopAttack(int square,long occupied)
    {
        return rayAttack(upLeft,square,occupied)|rayAttack(upRight,square,occupied)|rayAttack(downLeft,square,occupied)|rayAttack(downRight,square,occupied);
    }

}
