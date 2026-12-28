public class Search
{
    private static final int checkmate = 100000;
    private final boolean helper;
    public static volatile boolean positionRepeated=false;
    private int tablebasePieces=0;
    private boolean tablebaseRoot=false;
    private int tablebaseRootScore=0;
    public Search(boolean helper)
    {
        this.helper=helper;
    }
    public int negamax(Board board,int depth,int individualMovementCount,int alpha,int beta,boolean nullAllowed)
    {
        positionSeen++;
        int excludedMove=0;
        if(individualMovementCount<128)
        {
            excludedMove=excludedMoveAt[individualMovementCount];
        }
        boolean inCheck=takeKnownInCheck(board,individualMovementCount);
        peekAtClock();
        if(timesUp)
        {
            return 0;
        }
        if(board.isRepetition())
        {
            return 0;
        }
        if(inCheck&&individualMovementCount<100)
        {
            depth++;
        }
        if(depth==0)
        {
            setKnownInCheck(individualMovementCount,inCheck?1:0);
            return quiescence(board, alpha, beta, individualMovementCount);
        }
        if(board.halfmoveClock>=100&&!inCheck)
        {
            return 0;
        }
        int originalAlpha = alpha;
        int transpositionTableIndex = TranspositionTable.find(board.hash);
        int tableMove=0;
        int singularTableScore=0;
        int singularTableFlag=TranspositionTable.upper;
        int singularTableDepth=0;
        if(transpositionTableIndex!=-1)
        {
            tableMove=TranspositionTable.moveAt(transpositionTableIndex);
            singularTableScore=scorefromTable(TranspositionTable.scoreAt(transpositionTableIndex),individualMovementCount);
            singularTableFlag=TranspositionTable.flagAt(transpositionTableIndex);
            singularTableDepth=TranspositionTable.depthAt(transpositionTableIndex);
        }
        int neededDepth=depth;
        if(depth>=2&&tableMove==0)
        {
            neededDepth=depth-1;
        }
        if(excludedMove==0&&transpositionTableIndex!=-1&&TranspositionTable.depthAt(transpositionTableIndex)>=neededDepth)
        {
            int transpositionTableScore = scorefromTable(TranspositionTable.scoreAt(transpositionTableIndex),individualMovementCount);
            int transpositionTableFlag = TranspositionTable.flagAt(transpositionTableIndex);
            if(transpositionTableFlag ==TranspositionTable.exact)
            {
                return transpositionTableScore;
            }
            if(transpositionTableFlag==TranspositionTable.lower&&transpositionTableScore>=beta)
            {
                return transpositionTableScore;
            }
            if(transpositionTableFlag==TranspositionTable.upper&&transpositionTableScore<=alpha)
            {
                return transpositionTableScore;
            }
        }
        if(beta-alpha==1&&excludedMove==0&&transpositionTableIndex!=-1&&singularTableFlag!=TranspositionTable.upper&&singularTableDepth>=depth-4&&singularTableScore>=beta+300&&Math.abs(singularTableScore)<checkmate-1000&&Math.abs(beta)<checkmate-1000)
        {
            return beta+300;
        }
        if(tablebasePieces>0&&board.pieceCount<=tablebasePieces&&board.halfmoveClock==0)
        {
            int tablebaseResult=Syzygy.probeWdl(board);
            if(tablebaseResult!=Syzygy.failed)
            {
                int tablebaseScore=0;
                if(tablebaseResult==2)
                {
                    tablebaseScore=Syzygy.tablebaseWin-individualMovementCount;
                }
                if(tablebaseResult==-2)
                {
                    tablebaseScore=-Syzygy.tablebaseWin+individualMovementCount;
                }
                TranspositionTable.store(board.hash,Math.min(depth+6,63),tablebaseScore,TranspositionTable.exact,0);
                return tablebaseScore;
            }
        }
        if(depth>=2&&(transpositionTableIndex==-1||TranspositionTable.moveAt(transpositionTableIndex)==0))
        {
            depth--;
        }
        int staticEval=0;
        if(!inCheck)
        {
            staticEval=evaluatePosition(board);
        }
        int rawEval=staticEval;
        if(!inCheck&&transpositionTableIndex!=-1)
        {
            int tableScore=scorefromTable(TranspositionTable.scoreAt(transpositionTableIndex),individualMovementCount);
            int tableFlag=TranspositionTable.flagAt(transpositionTableIndex);
            if(Math.abs(tableScore)<checkmate-1000&&(tableFlag==TranspositionTable.exact||(tableFlag==TranspositionTable.lower&&tableScore>staticEval)||(tableFlag==TranspositionTable.upper&&tableScore<staticEval)))
            {
                staticEval=tableScore;
            }
        }
        if(individualMovementCount<128)
        {
            if(inCheck)
            {
                staticEvalAt[individualMovementCount]=noEval;
            }
            else
            {
                staticEvalAt[individualMovementCount]=rawEval;
            }
        }
        boolean improving=false;
        if(!inCheck&&individualMovementCount>=2&&individualMovementCount<128&&staticEvalAt[individualMovementCount-2]!=noEval&&rawEval>staticEvalAt[individualMovementCount-2])
        {
            improving=true;
        }
        if(!inCheck&&rawEval>=beta)
        {
            improving=true;
        }
        int improvingStep=0;
        if(improving)
        {
            improvingStep=1;
        }
        boolean pvNode=beta-alpha>1;
        int futureMargin=121*depth-98*improvingStep;
        if(depth>3)
        {
            futureMargin+=40*(depth-3)*(depth-3);
        }
        int lastMove=board.lastMove();
        if(lastMove!=0&&!Move.unbitpackcapturePosition(lastMove)&&Move.unbitpackpromotionPosition(lastMove)==0)
        {
            int lastMoveHistory=history[board.whiteToMove?1:0][Move.unbitpackcurrentPosition(lastMove)][Move.unbitpackchangedPosition(lastMove)];
            futureMargin+=Math.max(-50,Math.min(50,lastMoveHistory/16));
        }
        if(!pvNode&&!inCheck&&excludedMove==0&&depth<=6&&beta<checkmate-1000&&beta>-checkmate+1000&&staticEval-futureMargin>=beta)
        {
            return staticEval;
        }
        if(nullAllowed&&!inCheck&&depth>=3&&beta<checkmate-1000&&hasPieces(board)&&staticEval>=beta+13)
        {
            board.makeNullMove();
            if(individualMovementCount<150)
            {
                movedPieceSquareAt[individualMovementCount]=-1;
            }
            int nullMoveReduction=(2438+depth*313+Math.min(3072,(staticEval-beta)*74/64))>>10;
            if(tableMove!=0&&Move.unbitpackcapturePosition(tableMove))
            {
                nullMoveReduction++;
            }
            int nullDepth=depth-1-nullMoveReduction;
            if(nullDepth<0)
            {
                nullDepth=0;
            }
            int nullMoveScore = -negamax(board,nullDepth,individualMovementCount+1,-beta,-beta+1,false);
            board.unmakeNullMove();
            if(timesUp)
            {
                return 0;
            }
            if(nullMoveScore>=beta)
            {
                if(nullMoveScore>=checkmate-1000)
                {
                    return beta;
                }
                return nullMoveScore;
            }

        }
        int[] moves=MoveGenerator.generateMove(board,false,inCheck);
        int previousMove=board.lastMove();
        currentCounterMove=0;
        if(previousMove!=0)
        {
            currentCounterMove=counterMoves[Move.unbitpackcurrentPosition(previousMove)][Move.unbitpackchangedPosition(previousMove)];
        }
        long[]pickKeys = pickKeysAt[Math.min(individualMovementCount,149)*2+(excludedMove!=0?1:0)];
        int moveCount=moves.length;
        boolean tableMoveFirst=prepareMoves(board,moves,moveCount,pickKeys,individualMovementCount,tableMove);
        int counterMoveHere =currentCounterMove;;
        int singularExtension=0;
        if(excludedMove==0&&individualMovementCount>0&&individualMovementCount<100&&individualMovementCount<2*rootDepth&&depth>=7&&tableMoveFirst&&singularTableFlag!=TranspositionTable.upper&&singularTableDepth>=depth-3&&Math.abs(singularTableScore)<checkmate-1000)
        {
            int singularBeta=singularTableScore-depth*22/8;
            excludedMoveAt[individualMovementCount]=tableMove;
            setKnownInCheck(individualMovementCount,inCheck?1:0);
            int singularScore=negamax(board,(depth-1)/2,individualMovementCount,singularBeta-1,singularBeta,false);
            excludedMoveAt[individualMovementCount]=0;
            if(timesUp)
            {
                return 0;
            }
            if(singularScore<singularBeta)
            {
                singularExtension=1;
            }
            else if(singularBeta>=beta)
            {
                return singularBeta;
            }
            else if(singularTableScore>=beta)
            {
                singularExtension=-1;
            }
        }
        int bestMove = 0;
        int bestScore=-checkmate-1;
        int moveNumber = 0;
        int triedQuietCount=0;
        int[] triedQuietMoves =triedQuietMovesAt[Math.min(individualMovementCount,127)];
        boolean mover = board.whiteToMove;
        int legalMoveCount=0;
        boolean skipQuietMoves=false;
        int ownKingSquare=board.kingSquare[mover?0:1];
        int enemyKingSquare=board.kingSquare[mover?1:0];
        long ownPieces=mover?board.whitePieces:board.blackPieces;
        long occupied=board.whitePieces|board.blackPieces;
        long pinned=inCheck?0:MoveGenerator.shields(board,ownKingSquare,!mover,ownPieces);
        long discoverers=MoveGenerator.shields(board,enemyKingSquare,mover,ownPieces);
        long straightCheck=Bitboard.rookAttack(enemyKingSquare,occupied);
        long diagonalCheck=Bitboard.bishopAttack(enemyKingSquare,occupied);
        for(int pickIndex=0;pickIndex<moveCount;pickIndex++)
        {
            int move=pickMove(board,pickKeys,pickIndex,moveCount);
            if(move==excludedMove)
            {
                continue;
            }
            if(!pvNode&&!inCheck&&depth<=3&&moveNumber>0&&Move.unbitpackcapturePosition(move)&&Move.unbitpackpromotionPosition(move)==0&&pickKeys[pickIndex]<0&&staticExchange(board,move)<-99*depth)
            {
                continue;
            }
            boolean quietMove=!Move.unbitpackcapturePosition(move)&&Move.unbitpackpromotionPosition(move)==0;
            boolean isEnPassant=Move.unbitpackenPassant(move);
            boolean checksOpponent=!isEnPassant&&willGiveCheck(board,move,enemyKingSquare,mover,occupied,discoverers,straightCheck,diagonalCheck);
            if(skipQuietMoves&&quietMove&&!checksOpponent)
            {
                continue;
            }
            if(!inCheck&&!isEnPassant)
            {
                int from=Move.unbitpackcurrentPosition(move);
                int to=Move.unbitpackchangedPosition(move);
                if(from==ownKingSquare)
                {
                    if(MoveGenerator.isKingStepAttacked(board,from,to,!mover))
                    {
                        continue;
                    }
                }
                else if((pinned&(1L<<from))!=0&&Bitboard.directionBetween[ownKingSquare][from]!=Bitboard.directionBetween[ownKingSquare][to])
                {
                    continue;
                }
            }
            if(!pvNode&&!inCheck&&quietMove&&!checksOpponent&&moveNumber>0&&bestScore>-checkmate+1000)
            {
                int lateMoveCount=(293+depth*depth*83)/64;
                if(!improving)
                {
                    lateMoveCount=lateMoveCount/2+1;
                }
                if(depth<=4&&moveNumber>=lateMoveCount)
                {
                    skipQuietMoves=true;
                    moveNumber++;
                    legalMoveCount++;
                    continue;
                }
                if(depth<=4&&staticEval+futilityMargin[depth]<=alpha)
                {
                    skipQuietMoves=true;
                    moveNumber++;
                    legalMoveCount++;
                    continue;
                }
            }
            int score;
            boolean reduce = false;
            int lmrFollowUp=0;
            if(moveNumber>=3&&depth>3&&!inCheck&&quietMove&&!checksOpponent)
            {
                reduce =true;
                if(individualMovementCount<128)
                {
                    lmrFollowUp=followUpScore(board,move,individualMovementCount);
                }
            }
            board.makeMove(move);
            if(isEnPassant)
            {
                if(MoveGenerator.isKingAttacked(board,mover))
                {
                    board.unmakeMove();
                    continue;
                }
                checksOpponent=MoveGenerator.isKingAttacked(board,!mover);
            }
            legalMoveCount++;
            setMovedPieceSquare(individualMovementCount,move,board);
            if(moveNumber==0)
            {
                int moveExtension=0;
                if(move==tableMove)
                {
                    moveExtension=singularExtension;
                }
                setKnownInCheck(individualMovementCount+1,checksOpponent?1:0);
                score=-negamax(board,depth-1+moveExtension,individualMovementCount+1,-beta,-alpha,true);
            }
            else
            {
                int reduction=0;
                if(reduce)
                {
                    reduction=lateMoveReduction[Math.min(depth,63)][Math.min(moveNumber,63)];
                    if(pvNode)
                    {
                        reduction-=517;
                    }
                    if(!improving)
                    {
                        reduction+=8;
                    }
                    if(move==counterMoveHere||(individualMovementCount<128&&(move==killers[individualMovementCount][0]||move==killers[individualMovementCount][1])))
                    {
                        reduction+=236;
                    }
                    if(tableMove!=0&&Move.unbitpackcapturePosition(tableMove))
                    {
                        reduction+=259;
                    }
                    reduction=reduction>>10;
                    int moverIndex;
                    if(mover)
                    {
                        moverIndex=0;
                    }
                    else
                    {
                        moverIndex=1;
                    }
                    int moveHistoryScore=history[moverIndex][Move.unbitpackcurrentPosition(move)][Move.unbitpackchangedPosition(move)]+lmrFollowUp*87/64;
                    reduction=reduction-Math.max(-2,Math.min(2,moveHistoryScore/1868));
                    if(reduction<0)
                    {
                        reduction=0;
                    }
                    if(depth-1-reduction<1)
                    {
                        reduction=depth-2;
                    }
                }
                setKnownInCheck(individualMovementCount+1,checksOpponent?1:0);
                score=-negamax(board,depth-1-reduction,individualMovementCount+1,-alpha-1,-alpha,true);
                if(score>alpha&&reduction>0)
                {
                    setKnownInCheck(individualMovementCount+1,checksOpponent?1:0);
                    score=-negamax(board,depth-1,individualMovementCount+1,-alpha-1,-alpha,true);
                }
                if(score>alpha&&score<beta)
                {
                    setKnownInCheck(individualMovementCount+1,checksOpponent?1:0);
                    score=-negamax(board,depth-1,individualMovementCount+1,-beta,-alpha,true);
                }
            }
            board.unmakeMove();
            if(timesUp)
            {
                return 0;
            }
            if(score>=beta) {
                if (!Move.unbitpackcapturePosition(move))
                {
                    int sideIndex;
                    if (board.whiteToMove)
                    {
                        sideIndex = 0;
                    }
                    else
                    {
                        sideIndex = 1;
                    }
                    history[sideIndex][Move.unbitpackcurrentPosition(move)][Move.unbitpackchangedPosition(move)] += depth * depth;
                    int followUpBonus =Math.min(depth*depth*10,1611);
                    rewardFollowUp(board,move,individualMovementCount,followUpBonus);
                    for(int i=0;i<triedQuietCount;i++)
                    {
                        int triedMove= triedQuietMoves[i];
                        rewardFollowUp(board,triedMove,individualMovementCount,-followUpBonus);
                        int triedFrom=Move.unbitpackcurrentPosition(triedMove);
                        int triedTo=Move.unbitpackchangedPosition(triedMove);
                        history[sideIndex][triedFrom][triedTo]=Math.max(history[sideIndex][triedFrom][triedTo]-depth*depth,-6000);
                    }
                    if(previousMove!=0)
                    {
                        counterMoves[Move.unbitpackcurrentPosition(previousMove)][Move.unbitpackchangedPosition(previousMove)]=move;
                    }
                    if (individualMovementCount < 128 && killers[individualMovementCount][0] != move)
                    {
                        killers[individualMovementCount][1] = killers[individualMovementCount][0];
                        killers[individualMovementCount][0] = move;
                    }
                }
                if(excludedMove==0)
                {
                    TranspositionTable.store(board.hash, depth,scoreToTable(score,individualMovementCount), TranspositionTable.lower, move);
                }
                return score;
            }
            if(score>bestScore)
            {
                bestScore=score;
            }
            if(score>alpha)
            {
                alpha=score;
                bestMove=move;
            }
            if(!Move.unbitpackcapturePosition(move)&&Move.unbitpackpromotionPosition(move)==0&&triedQuietCount<256)
            {
                triedQuietMoves[triedQuietCount++]=move;
            }
            moveNumber++;
        }
        if(legalMoveCount==0)
        {
            if(excludedMove!=0)
            {
                return alpha;
            }
            if(inCheck)
            {
                return -checkmate+individualMovementCount;
            }
            return 0;
        }
        if(board.halfmoveClock>=100)
        {
            return 0;
        }
        int flag;
        if(bestScore>originalAlpha)
        {
            flag=TranspositionTable.exact;
        }
        else
        {
            flag=TranspositionTable.upper;
        }
        if(excludedMove==0)
        {
            TranspositionTable.store(board.hash,depth,scoreToTable(bestScore,individualMovementCount),flag,bestMove);
        }
        return bestScore;
    }
    private final int[] excludedMoveAt=new int[130];
    private int optimism=0;
    private boolean rootWhite=true;
    private int evaluatePosition(Board board)
    {
        int score=Evaluator.evaluate(board);
        int optimismShare=optimism*board.pieceCount/32;
        if(board.whiteToMove==rootWhite)
        {
            return score+optimismShare;
        }
        return score-optimismShare;
    }
    private int rootDepth=0;
    private static final int[] value = {0,100,320,330,500,900,20000};
    private static final int[] futilityMargin={0,165,322,479,636};
    private static final int[] exchangeValue={0,100,320,330,500,900,20000};
    private static final int[] seeKnightRow = {-2,-2,-1,-1,1,1,2,2};
    private static final int[] seeKnightColumn={-1,1,-2,2,-2,2,-1,1};
    private static final int[] seeDiagonalRow = {-1,-1,1,1};
    private static final int[] seeDiagonalColumn={-1,1,-1,1};
    private static final int[] seeStraightRow = {-1,1,0,0};
    private static final int[] seeStraightColumn={0,0,-1,1};
    private final int[] wValue=new int[40];
    private static int cheapestAttacker(Board board,int target,boolean white,long removedSquare)
    {
        int sign=white?1:-1;
        long[] pieceBitboard=board.pieceBitboard;
        long attackers=Bitboard.pawnAttacks[white?1:0][target]&pieceBitboard[sign*Board.Pawn+6]&~removedSquare;
        if(attackers!=0)
        {
            return Long.numberOfTrailingZeros(attackers);
        }
        attackers=Bitboard.horsyAttack[target]&pieceBitboard[sign*Board.Knight+6]&~removedSquare;
        if(attackers!=0)
        {
            return Long.numberOfTrailingZeros(attackers);
        }
        long occupied=(board.whitePieces|board.blackPieces)&~removedSquare;
        long diagonalReach=Bitboard.bishopAttack(target,occupied);
        attackers=diagonalReach&pieceBitboard[sign*Board.Bishop+6]&~removedSquare;
        if(attackers!=0)
        {
            return Long.numberOfTrailingZeros(attackers);
        }
        long straightReach=Bitboard.rookAttack(target,occupied);
        attackers=straightReach&pieceBitboard[sign*Board.Rook+6]&~removedSquare;
        if(attackers!=0)
        {
            return Long.numberOfTrailingZeros(attackers);
        }
        attackers=(diagonalReach|straightReach)&pieceBitboard[sign*Board.Queen+6]&~removedSquare;
        if(attackers!=0)
        {
            return Long.numberOfTrailingZeros(attackers);
        }
        attackers=Bitboard.kingAttack[target]&pieceBitboard[sign*Board.King+6]&~removedSquare;
        if(attackers!=0)
        {
            return Long.numberOfTrailingZeros(attackers);
        }
        return -1;
    }
    private int staticExchange(Board board,int move)
    {
        int from=Move.unbitpackcurrentPosition(move);
        int to=Move.unbitpackchangedPosition(move);
        int victim=Math.abs(board.squares[to]);
        if(Move.unbitpackenPassant(move))
        {
            victim=Board.Pawn;
        }
        int attackerType=Math.abs(board.squares[from]);
        long removedSquares=1L<<from;
        boolean white=board.squares[from]<0;
        int exchangeDepth=0;
        wValue[0]=exchangeValue[victim];
        while(exchangeDepth<38)
        {
            exchangeDepth++;
            wValue[exchangeDepth]=exchangeValue[attackerType]-wValue[exchangeDepth-1];
            if(Math.max(-wValue[exchangeDepth-1],wValue[exchangeDepth])<0)
            {
                break;
            }
            int nextSquare=cheapestAttacker(board,to,white,removedSquares);
            if(nextSquare<0)
            {
                break;
            }
            attackerType=Math.abs(board.squares[nextSquare]);
            removedSquares|=1L<<nextSquare;
            white=!white;
        }
        while(--exchangeDepth>0)
        {
            wValue[exchangeDepth-1]=-Math.max(-wValue[exchangeDepth-1], wValue[exchangeDepth]);
        }
        return wValue[0];
    }
    private boolean loseMaterial(Board board,int move)
    {
        int from=Move.unbitpackcurrentPosition(move);
        int to=Move.unbitpackchangedPosition(move);
        int victim=Math.abs(board.squares[to]);
        if(Move.unbitpackenPassant(move))
        {
            victim=Board.Pawn;
        }
        int attackerType=Math.abs(board.squares[from]);
        if(exchangeValue[attackerType]<=exchangeValue[victim])
        {
            return false;
        }
        return exchangeBelow(board,move,0);
    }
    private static boolean exchangeBelow(Board board,int move,int threshold)
    {
        int from=Move.unbitpackcurrentPosition(move);
        int to=Move.unbitpackchangedPosition(move);
        int victim=Move.unbitpackenPassant(move)?Board.Pawn:Math.abs(board.squares[to]);
        int balance=exchangeValue[victim]-threshold;
        if(balance<0)
        {
            return true;
        }
        balance=exchangeValue[Math.abs(board.squares[from])]-balance;
        if(balance<=0)
        {
            return false;
        }
        long[] pieceBitboard=board.pieceBitboard;
        long diagonalPieces=pieceBitboard[6+Board.Bishop]|pieceBitboard[6-Board.Bishop]|pieceBitboard[6+Board.Queen]|pieceBitboard[6-Board.Queen];
        long straightPieces=pieceBitboard[6+Board.Rook]|pieceBitboard[6-Board.Rook]|pieceBitboard[6+Board.Queen]|pieceBitboard[6-Board.Queen];
        long remaining=(board.whitePieces|board.blackPieces)&~(1L<<from);
        long attackers=(Bitboard.pawnAttacks[1][to]&pieceBitboard[6+Board.Pawn])
                |(Bitboard.pawnAttacks[0][to]&pieceBitboard[6-Board.Pawn])
                |(Bitboard.horsyAttack[to]&(pieceBitboard[6+Board.Knight]|pieceBitboard[6-Board.Knight]))
                |(Bitboard.kingAttack[to]&(pieceBitboard[6+Board.King]|pieceBitboard[6-Board.King]));
        boolean diagonalMatters=(Bitboard.diagonalLines[to]&diagonalPieces)!=0;
        boolean straightMatters=(Bitboard.straightLines[to]&straightPieces)!=0;
        if(diagonalMatters)
        {
            attackers|=Bitboard.bishopAttack(to,remaining)&diagonalPieces;
        }
        if(straightMatters)
        {
            attackers|=Bitboard.rookAttack(to, remaining)&straightPieces;
        }
        boolean white=board.squares[from]<0;
        int moverWins=1;
        while(true)
        {
            attackers&= remaining;
            long sideAttackers=attackers&(white?board.whitePieces:board.blackPieces);
            if(sideAttackers==0)
            {
                break;
            }
            moverWins^=1;
            int pieceType= Board.Pawn;
            long cheapest=0;
            while(pieceType<= Board.King)
            {
                cheapest= sideAttackers&pieceBitboard[white?6+pieceType:6-pieceType];
                if(cheapest!=0)
                {
                    break;
                }
                pieceType++;
            }
            balance= exchangeValue[pieceType]-balance;
            if(balance<moverWins)
            {
                break;
            }
            remaining&= ~(cheapest&-cheapest);
            if(diagonalMatters&&pieceType!=Board.Knight&&pieceType!=Board.Rook)
            {
                attackers|=Bitboard.bishopAttack(to,remaining)&diagonalPieces;
            }
            if(straightMatters&&pieceType>=Board.Rook)
            {
                attackers|=Bitboard.rookAttack(to,remaining)&straightPieces;
            }
            white=!white;
        }
        return moverWins==0;
    }

    private static boolean hasPieces(Board board)
    {
        int sign=board.whiteToMove?1:-1;
        long[] pieceBitboard=board.pieceBitboard;
        return (pieceBitboard[sign*Board.Knight+6]|pieceBitboard[sign*Board.Bishop+6]|pieceBitboard[sign*Board.Rook+6]|pieceBitboard[sign*Board.Queen+6])!=0;
    }
    private int scoreMove(Board board,int move,int individualMovementCount)
    {
        int score=0;
        int from=Move.unbitpackcurrentPosition(move);
        int to=Move.unbitpackchangedPosition(move);
        if(Move.unbitpackcapturePosition(move))
        {
            int victim =Math.abs(board.squares[to]);
            if(Move.unbitpackenPassant(move))
            {
                victim = Board.Pawn;
            }
            int attacker = Math.abs(board.squares[from]);
            score+=10000+value[victim]*10-value[attacker]/10;
            if(individualMovementCount!=129&&loseMaterial(board,move))
            {
                score-=20000;
            }
        }
        int promo = Move.unbitpackpromotionPosition(move);
        if(promo!=0)
        {
            score+=9000+value[promo];
        }
        boolean isKiller = false;

        if(individualMovementCount<128)
        {
            if(move==killers[individualMovementCount][0])
            {
                score+=8000;
                isKiller=true;
            }
            else if(move==killers[individualMovementCount][1])
            {
                score+=7000;
                isKiller=true;
            }
        }
        if(!isKiller&&!Move.unbitpackcapturePosition(move)&&promo==0)
        {
            int sideIndex;
            if(board.whiteToMove)
            {
                sideIndex=0;
            }
            else
            {
                sideIndex=1;
            }
            if(move==currentCounterMove)
            {
                score+=6500;
            }
            else
            {
                score+=Math.min(history[sideIndex][from][to]+(individualMovementCount<128?followUpScore(board,move,individualMovementCount)*66/64:0),6000);
            }
        }
        return score;
    }
    private final int [] orderScores =new int[256];
    private final long[][] pickKeysAt=new long[300][256];
    private final long[][] quiescenceKeysAt=new long[300][256];
    private static final int exchangeUnknown=1<<19;
    private boolean prepareMoves(Board board,int[] moves, int moveCount,long[] pickKeys, int individualMovementCount, int tableMove)
    {
        boolean tableMoveFound=false;
        int[] squares=board.squares;
        int[][] sideHistory=history[board.whiteToMove?0:1];
        int firstKiller=0;
        int secondKiller=0;
        short[] firstFollowUp=null;
        short[] secondFollowUp=null;
        if(individualMovementCount<128)
        {
            firstKiller=killers[individualMovementCount][0];
            secondKiller=killers[individualMovementCount][1];
            int first=earlierMove(individualMovementCount,1);
            int second=earlierMove(individualMovementCount,2);
            if(first>=0)
            {
                firstFollowUp=followUpHistory[first];
            }
            if(second>=0)
            {
                secondFollowUp=followUpHistory[second];
            }
        }
        for(int i=0;i<moveCount;i++)
        {
            int move=moves[i];
            long orderScore;
            int unknown=0;
            if(move==tableMove)
            {
                orderScore=Integer.MAX_VALUE;
                tableMoveFound=true;
            }
            else
            {
                int from=Move.unbitpackcurrentPosition(move);
                int to=Move.unbitpackchangedPosition(move);
                int promo=Move.unbitpackpromotionPosition(move);
                orderScore=0;
                if(promo!=0)
                {
                    orderScore=9000+value[promo];
                }
                if(Move.unbitpackcapturePosition(move))
                {
                    int victim=Move.unbitpackenPassant(move)?Board.Pawn:Math.abs(squares[to]);
                    int attacker=Math.abs(squares[from]);
                    orderScore+=10000+value[victim]*10-value[attacker]/10;
                    if(individualMovementCount!=129&&exchangeValue[attacker]>exchangeValue[victim])
                    {
                        unknown=exchangeUnknown;
                    }
                }
                else if(move==firstKiller)
                {
                    orderScore+=8000;
                }
                else if(move==secondKiller)
                {
                    orderScore+=7000;
                }
                else if(promo==0)
                {
                    if(move==currentCounterMove)
                    {
                        orderScore=6500;
                    }
                    else
                    {
                        int now=(squares[from]+6)*64+to;
                        int followUp=0;
                        if(firstFollowUp!=null)
                        {
                            followUp+=firstFollowUp[now];
                        }
                        if(secondFollowUp!=null)
                        {
                            followUp+=secondFollowUp[now];
                        }
                        orderScore=Math.min(sideHistory[from][to]+followUp*66/64,6000);
                    }
                }
            }
            pickKeys[i]=(orderScore<<32)|((long)(255-i)<<20)|unknown|move;
        }
        return tableMoveFound;
    }
    private static long checkExchange(Board board,long key)
    {
        key&=~(long)exchangeUnknown;
        if(exchangeBelow(board,(int)(key&0x7FFFF),0))
        {
            key-=20000L<<32;
        }
        return key;
    }
    private static int pickMove(Board board,long[] pickKeys,int pickIndex,int moveCount)
    {
        if(pickIndex==0)
        {
            int bestIndex=0;
            long bestKey;
            while(true)
            {
                bestIndex=0;
                bestKey=pickKeys[0];
                for(int i=1;i<moveCount;i++)
                {
                    if(pickKeys[i]>bestKey)
                    {
                        bestKey=pickKeys[i];
                        bestIndex=i;
                    }
                }
                if((bestKey&exchangeUnknown)==0)
                {
                    break;
                }
                pickKeys[bestIndex]=checkExchange(board,bestKey);
            }
            pickKeys[bestIndex]=pickKeys[0];
            pickKeys[0]=bestKey;
        }
        else if(pickIndex==1)
        {
            if((pickKeys[1]&exchangeUnknown)!=0)
            {
                pickKeys[1]=checkExchange(board,pickKeys[1]);
            }
            for(int i=2;i<moveCount;i++)
            {
                long key=pickKeys[i];
                if((key&exchangeUnknown)!=0)
                {
                    key=checkExchange(board,key);
                }
                int j=i-1;
                while(j>=1&&pickKeys[j]<key)
                {
                    pickKeys[j+1]=pickKeys[j];
                    j--;
                }
                pickKeys[j+1]=key;
            }
        }
        return (int)(pickKeys[pickIndex]&0x7FFFF);
    }
    private int[] orderMoves(Board board,int[] moves,int individualMovementCount)
    {
        int n=moves.length;
        int[] scores=orderScores;
        for(int i=0; i<n;i++)
        {
            scores[i] = scoreMove(board,moves[i],individualMovementCount);
        }
        for(int i=1;i<n;i++)
        {
            int m = moves[i];
            int s =scores[i];
            int j=i-1;
            while(j>=0&&scores[j]<s)
            {
                moves[j+1]=moves[j];
                scores[j+1]=scores[j];
                j--;
            }
            moves[j+1]=m;
            scores[j+1]=s;
        }
        return moves;
    }
    public static volatile boolean fixedMoveTime=false;
    public static volatile long softTimeMs=0;
    public static volatile boolean pondering=false;
    public static volatile long ponderHitTime=0;
    public static long ponderSoftMs=0;
    public static long ponderHardMs=0;
    private long clockPonderHit=0;
    private long loopPonderHit=0;
    public static void ponderHit()
    {
        softTimeMs=ponderSoftMs;
        fixedMoveTime=false;
        ponderHitTime=System.nanoTime();
        pondering=false;
    }
    public static int ponderMove(Board board,int bestMove)
    {
        int ponderMove=0;
        board.makeMove(bestMove);
        int transpositionTableIndex=TranspositionTable.find(board.hash);
        if(transpositionTableIndex!=-1)
        {
            int tableMove=TranspositionTable.moveAt(transpositionTableIndex);
            for(int move:MoveGenerator.generateLegalMoves(board))
            {
                if(move==tableMove)
                {
                    ponderMove=move;
                    break;
                }
            }
        }
        board.unmakeMove();
        return ponderMove;
    }
    private long doomsdayClock=Long.MAX_VALUE;
    private boolean timesUp = false;
    public static volatile int safeMove=0;
    public static volatile boolean stopRequested=false;
    private long positionSeen = 0;
    private static final int[][] lateMoveReduction=new int[64][64];
    static
    {
        for(int depth=1;depth<64;depth++)
        {
            for(int moveNumber=1;moveNumber<64;moveNumber++)
            {
                lateMoveReduction[depth][moveNumber]=(int)((85/100.0+Math.log(depth)*Math.log(moveNumber)*100.0/212)*1024);
            }
        }
    }
    private final int [][] killers=new int[128][2];
    private final short[][] followUpHistory=new short[832][832];
    private final int[] movedPieceSquareAt=new int[150];
    private void setMovedPieceSquare(int individualMovementCount,int move,Board board)
    {
        if(individualMovementCount<150)
        {
            int to=Move.unbitpackchangedPosition(move);
            movedPieceSquareAt[individualMovementCount]=(board.squares[to]+6)*64+to;
        }
    }
    private int earlierMove(int individualMovementCount,int pliesBack)
    {
        int ply=individualMovementCount-pliesBack;
        if(ply<0||ply>=150)
        {
            return -1;
        }
        return movedPieceSquareAt[ply];
    }
    private int followUpScore(Board board,int move,int individualMovementCount)
    {
        int now=(board.squares[Move.unbitpackcurrentPosition(move)]+6)*64+Move.unbitpackchangedPosition(move);
        int total=0;
        int first=earlierMove(individualMovementCount,1);
        if(first>=0)
        {
            total+=followUpHistory[first][now];
        }
        int second=earlierMove(individualMovementCount,2);
        if(second>=0)
        {
            total+=followUpHistory[second][now];
        }
        return total;
    }
    private void updateFollowUp(int earlier,int now,int bonus)
    {
        if(earlier<0)
        {
            return;
        }
        int value=followUpHistory[earlier][now];
        value+=bonus-value*Math.abs(bonus)/8192;
        followUpHistory[earlier][now]=(short)value;
    }
    private void rewardFollowUp(Board board,int move,int individualMovementCount,int bonus)
    {
        int now=(board.squares[Move.unbitpackcurrentPosition(move)]+6)*64+Move.unbitpackchangedPosition(move);
        updateFollowUp(earlierMove(individualMovementCount,1),now,bonus);
        updateFollowUp(earlierMove(individualMovementCount,2),now,bonus);
    }
    private final int[][][] history = new int[2][64][64];
    private static final int noEval=Integer.MIN_VALUE;
    private final int[] staticEvalAt=new int[130];
    private static boolean onSameLine(int firstSquare,int secondSquare)
    {
        int firstRow=firstSquare/8;
        int firstColumn=firstSquare%8;
        int secondRow=secondSquare/8;
        int secondColumn=secondSquare%8;
        return firstRow==secondRow||firstColumn==secondColumn||Math.abs(firstRow-secondRow)==Math.abs(firstColumn-secondColumn);
    }
    private static boolean mightExposeKing(int move,int ownKingSquare)
    {
        int from=Move.unbitpackcurrentPosition(move);
        return from==ownKingSquare||Move.unbitpackenPassant(move)||onSameLine(from,ownKingSquare);
    }
    private static boolean mightGiveCheck(int move,int enemyKingSquare)
    {
        if(enemyKingSquare==-1)
        {
            return false;
        }
        if(Move.unbitpackenPassant(move)||Move.unbitpackcastlingPosition(move))
        {
            return true;
        }
        long movedSquare = (1L<<Move.unbitpackcurrentPosition(move))|(1L<<Move.unbitpackchangedPosition(move));
        return ((Bitboard.straightLines[enemyKingSquare]|Bitboard.diagonalLines[enemyKingSquare]|Bitboard.horsyAttack[enemyKingSquare])&movedSquare)!=0;
    }
    private static boolean sliderBehind(Board board,int kingSquare,int throughSquare,boolean sliderIsWhite)
    {
        int direction=Bitboard.directionBetween[kingSquare][throughSquare];
        if(direction<0)
        {
            return false;
        }
        long blockers=Bitboard.rays[direction][kingSquare]&(board.whitePieces|board.blackPieces);
        if(blockers==0)
        {
            return false;
        }
        int blockerSquare=Bitboard.firstBlocker(direction,blockers);
        int piece=board.squares[blockerSquare];
        if((piece>0)!=sliderIsWhite)
        {
            return false;
        }
        int pieceType=Math.abs(piece);
        return pieceType==Board.Queen||(direction<4&&pieceType==Board.Rook)||(direction>=4&&pieceType==Board.Bishop);
    }
    private static boolean willGiveCheck(Board board, int move,int enemyKingSquare,boolean mover,long occupied,long discovers,long straightCheck,long diagonalCheck)
    {
        int from=Move.unbitpackcurrentPosition(move);
        int to = Move.unbitpackchangedPosition(move);
        if((discovers&(1L<<from))!=0&&Bitboard.directionBetween[enemyKingSquare][from]!=Bitboard.directionBetween[enemyKingSquare][to])
        {
            return true;
        }
        int promo=Move.unbitpackpromotionPosition(move);
        if(promo!=0)
        {
            long remaining= occupied&~(1L<<from);
            long reach=0;
            if(promo==Board.Knight)
            {
                reach = Bitboard.horsyAttack[to];
            }
            if(promo==Board.Rook||promo==Board.Queen)
            {
                reach = Bitboard.rookAttack(to,remaining);
            }
            if(promo==Board.Bishop||promo==Board.Queen)
            {
                reach|= Bitboard.bishopAttack(to,remaining);
            }
            return (reach&(1L<<enemyKingSquare))!=0;
        }
        if(Move.unbitpackcastlingPosition(move))
        {
            return (Bitboard.rookAttack((from+to)/2,occupied&~(1L<<from))&(1L<<enemyKingSquare))!=0;
        }
        long checkSquares;
        switch (Math.abs(board.squares[from]))
        {
            case Board.Pawn:
                checkSquares = Bitboard.pawnAttacks[mover?1:0][enemyKingSquare];
                break;
            case Board.Knight:
                checkSquares = Bitboard.horsyAttack[enemyKingSquare];
                break;
            case Board.Bishop:
                checkSquares=diagonalCheck;
                break;
            case Board.Rook:
                checkSquares=straightCheck;
                break;
            case Board.Queen:
                checkSquares=straightCheck|diagonalCheck;
                break;
            default:
                checkSquares=0;
        }
        return (checkSquares&(1L<<to))!=0;
    }
    private static boolean leavesKingAttacked(Board board,int move,int ownKingSquare,boolean mover,boolean inCheck)
    {
        int from=Move.unbitpackcurrentPosition(move);
        if(inCheck||from==ownKingSquare||ownKingSquare==-1||Move.unbitpackenPassant(move))
        {
            return MoveGenerator.isKingAttacked(board,mover);
        }
        boolean attacked=from!=ownKingSquare&&sliderBehind(board,ownKingSquare,from,!mover);
        return attacked;
    }
    private static boolean givesCheck(Board board,int move,int enemyKingSquare,boolean mover)
    {
        if(enemyKingSquare==-1)
        {
            return false;
        }
        if(Move.unbitpackenPassant(move)||Move.unbitpackcastlingPosition(move)||Move.unbitpackpromotionPosition(move)!=0)
        {
            return MoveGenerator.isKingAttacked(board,!mover);
        }
        int from=Move.unbitpackcurrentPosition(move);
        int to=Move.unbitpackchangedPosition(move);
        int pieceType=Math.abs(board.squares[to]);
        int rowGap=enemyKingSquare/8-to/8;
        int columnGap=enemyKingSquare%8-to%8;
        boolean check=false;
        if(pieceType==Board.Pawn)
        {
            check=Math.abs(columnGap)==1&&rowGap==(mover?-1:1);
        }
        else if(pieceType==Board.Knight)
        {
            check=Math.abs(rowGap*columnGap)==2;
        }
        else if(pieceType!=Board.King)
        {
            check=sliderBehind(board,enemyKingSquare,to,mover);
        }
        if(!check)
        {
            check=sliderBehind(board,enemyKingSquare,from,mover);
        }
        return check;
    }
    private final int[] knownInCheckAt=new int[140];
    {
        java.util.Arrays.fill(knownInCheckAt,-1);
    }
    private boolean takeKnownInCheck(Board board,int individualMovementCount)
    {
        if(individualMovementCount<140)
        {
            int known=knownInCheckAt[individualMovementCount];
            knownInCheckAt[individualMovementCount]=-1;
            if(known!=-1)
            {
                return known==1;
            }
        }
        return MoveGenerator.isKingAttacked(board,board.whiteToMove);
    }
    private void setKnownInCheck(int individualMovementCount,int known)
    {
        if(individualMovementCount<140)
        {
            knownInCheckAt[individualMovementCount]=known;
        }
    }
    private final int[][] triedQuietMovesAt=new int[128][256];
    private final int[][] counterMoves=new int[64][64];
    private int currentCounterMove=0;
    private void peekAtClock()
    {
        if(stopRequested)
        {
            timesUp=true;
            return;
        }
        if((positionSeen&2047)==0)
        {
            if(ponderHitTime!=clockPonderHit)
            {
                clockPonderHit=ponderHitTime;
                doomsdayClock=clockPonderHit+ponderHardMs*1000000L;
            }
            if(System.nanoTime()>=doomsdayClock)
            {
                timesUp=true;
            }
        }
    }
    public int search(Board board,int maxDepth, long timeMs) {
        doomsdayClock = System.nanoTime() + timeMs*1000000L;
        clockPonderHit=0;
        loopPonderHit=0;
        timesUp = false;
        positionSeen = 0;
        for(int i=0;i<128;i++)
        {
            killers[i][0]=0;
            killers[i][1]=0;
        }
        for(int side=0;side<2;side++)
        {
            for(int from=0;from<64;from++)
            {
                for(int to=0;to<64;to++)
                {
                    history[side][from][to]=history[side][from][to]/2;
                }
            }
        }
        long startTime = System.nanoTime();
        long budgetNanos=timeMs*1000000L;
        if(softTimeMs>0&&softTimeMs<timeMs)
        {
            budgetNanos=softTimeMs*1000000L;
        }
        staticEvalAt[0]=noEval;
        staticEvalAt[1]=noEval;
        int[] rootMoves = MoveGenerator.generateLegalMoves(board);
        if (rootMoves.length == 0) {
            return 0;
        }
        tablebasePieces=Syzygy.maxPieces;
        tablebaseRoot=false;
        if(Syzygy.maxPieces>0&&board.pieceCount<=Syzygy.maxPieces)
        {
            int[] tablebaseRank=new int[rootMoves.length];
            int tablebaseAnswer=Syzygy.rankRootMoves(board,rootMoves,tablebaseRank,positionRepeated);
            if(tablebaseAnswer!=0)
            {
                int bestRank=tablebaseRank[0];
                for(int rank:tablebaseRank)
                {
                    if(rank>bestRank)
                    {
                        bestRank=rank;
                    }
                }
                int[] keptMoves=new int[rootMoves.length];
                int keptCount=0;
                for(int i=0;i<rootMoves.length;i++)
                {
                    if(tablebaseRank[i]==bestRank)
                    {
                        keptMoves[keptCount++]=rootMoves[i];
                    }
                }
                rootMoves=java.util.Arrays.copyOf(keptMoves,keptCount);
                tablebaseRoot=true;
                tablebaseRootScore=Syzygy.scoreFromRank(bestRank);
                if(tablebaseAnswer==2||bestRank<=0)
                {
                    tablebasePieces=0;
                }
            }
        }
        for(int from=0;from<64;from++)
        {
            for(int to=0;to<64;to++)
            {
                counterMoves[from][to]=0;
            }
        }
        for(short[] followUps:followUpHistory)
        {
            for(int i=0;i<followUps.length;i++)
            {
                followUps[i] = (short)(followUps[i]/2);
            }
        }
        currentCounterMove=0;
        rootMoves = orderMoves(board, rootMoves,0);
        int bestMove = rootMoves[0];
        if(!helper)
        {
            safeMove=bestMove;
        }
        int previousScore=0;
        int stableCount=0;
        int previousBestMove=0;
        boolean scoreFell=false;
        for (int depth = 1; depth <= maxDepth; depth++)
        {
            if(ponderHitTime!=loopPonderHit)
            {
                loopPonderHit=ponderHitTime;
                startTime=loopPonderHit;
                budgetNanos=softTimeMs*1000000L;
            }
            rootDepth=depth;
            rootWhite=board.whiteToMove;
            optimism= 8* previousScore/(Math.abs(previousScore)+90);
            long softPercent=61;
            if(depth>6&&stableCount>=3)
            {
                softPercent=31;
            }
            if(depth>6&&stableCount==0)
            {
                softPercent=76;
            }
            if(depth>6&&scoreFell)
            {
                softPercent=100;
            }
            if(!fixedMoveTime&&depth>1&&System.nanoTime()-startTime>budgetNanos*softPercent/100)
            {
                break;
            }
            int window=38;
            int alpha;
            int beta;
            if(depth>=5)
            {
                alpha=previousScore-window;
                beta=previousScore+window;
            }
            else
            {
                alpha = -checkmate - 1;
                beta = checkmate + 1;
            }
            int sofarBest=0;
            while(true)
            {
                sofarBest = 0;
                boolean failHigh = false;
                boolean firstRootMove = true;
                for (int move : rootMoves)
                {
                    board.makeMove(move);
                    setMovedPieceSquare(0,move,board);
                    int score;
                    if (firstRootMove) {
                        score = -negamax(board, depth - 1, 1, -beta, -alpha, true);
                        firstRootMove = false;
                    } else {
                        score = -negamax(board, depth - 1, 1, -alpha - 1, -alpha, true);
                        if (score > alpha && !timesUp) {
                            score = -negamax(board, depth - 1, 1, -beta, -alpha, true);
                        }
                    }
                    board.unmakeMove();
                    if (timesUp) {
                        if (sofarBest != 0) {
                            bestMove = sofarBest;
                        }
                        break;
                    }
                    if (score > alpha) {
                        alpha = score;
                        sofarBest = move;
                    }
                    if (score >= beta) {
                        failHigh = true;
                        break;
                    }
                }
                if (timesUp) {
                    break;
                }
                if (failHigh || sofarBest == 0) {
                    window = window * 4;
                    if (window >= 1000) {
                        alpha = -checkmate - 1;
                        beta = checkmate + 1;
                    } else {
                        alpha = previousScore - window;
                        beta = previousScore + window;
                    }
                    continue;
                }
                break;
            }
            if(timesUp)
            {
                break;
            }
            bestMove = sofarBest;
            if(!helper)
            {
                safeMove=bestMove;
            }
            scoreFell=depth>1&&alpha<previousScore-22;
            previousScore=alpha;
            if(bestMove==previousBestMove)
            {
                stableCount++;
            }
            else
            {
                stableCount=0;
            }
            previousBestMove=bestMove;
            if(!helper)
            {
                System.out.println("info depth " + depth + " score " + scoreToUci(tablebaseRoot&&Math.abs(alpha)<checkmate-1000?tablebaseRootScore:alpha) + " nodes " + positionSeen + " time " + (System.nanoTime() - startTime) / 1000000 + " pv " + principalVariation(board, bestMove, depth));
            }
            for (int i = 0; i < rootMoves.length; i++) {
                if (rootMoves[i] == bestMove) {
                    for (int j = i; j > 0; j--) {
                        rootMoves[j] = rootMoves[j - 1];
                    }
                    rootMoves[0] = bestMove;
                    break;
                }
            }
        }
        return bestMove;
    }
    private static String principalVariation(Board board,int firstMove,int depth)
    {
        String line=Uci.moveToString(firstMove);
        board.makeMove(firstMove);
        int individualMovementCount=1;
        while(individualMovementCount<depth)
        {
            int transpositionTableIndex=TranspositionTable.find(board.hash);
            if(transpositionTableIndex==-1)
            {
                break;
            }
            int tableMove=TranspositionTable.moveAt(transpositionTableIndex);
            boolean isLegal=false;
            for(int move:MoveGenerator.generateLegalMoves(board))
            {
                if(move==tableMove)
                {
                    isLegal=true;
                    break;
                }
            }
            if(!isLegal)
            {
                break;
            }
            line=line+" "+Uci.moveToString(tableMove);
            board.makeMove(tableMove);
            individualMovementCount++;
        }
        for(int i=0;i<individualMovementCount;i++)
        {
            board.unmakeMove();
        }
        return line;
    }
    private static String scoreToUci(int score)
    {
        if(score>checkmate-1000)
        {
            int individualMovementCount=checkmate-score;
            return"mate "+(individualMovementCount+1)/2;
        }
        if(score<-checkmate+1000)
        {
            int individualMovementCount=checkmate+score;
            return"mate -"+(individualMovementCount+1)/2;
        }
        return "cp "+score;
    }
    private int quiescence(Board board,int alpha,int beta,int individualMovementCount)
    {
        positionSeen++;
        boolean inCheck=takeKnownInCheck(board,individualMovementCount);
        peekAtClock();
        if(timesUp)
        {
            return 0;
        }
        int bestScore=-checkmate-1;
        int standPat=0;
        if(!inCheck)
        {
            int currentEval = evaluatePosition(board);
            standPat=currentEval;
            if(currentEval>=beta)
            {
                return currentEval;
            }
            bestScore=currentEval;
            if(currentEval>alpha)
            {
                alpha = currentEval;
            }
        }
        int[] moves = MoveGenerator.generateMove(board,!inCheck,inCheck);
        currentCounterMove=0;
        long[] pickKeys = quiescenceKeysAt[Math.min(individualMovementCount,299)];
        int moveCount=moves.length;
        prepareMoves(board,moves,moveCount,pickKeys,inCheck?128:129,0);
        int firstLosingCapture=moveCount;
        boolean mover = board.whiteToMove;
        int legalMoveCount = 0;
        for(int moveIndex=0;moveIndex<firstLosingCapture;moveIndex++)
        {
            int move=pickMove(board,pickKeys,moveIndex,moveCount);
            if(!inCheck&&Move.unbitpackpromotionPosition(move)==0)
            {
                int victim=Math.abs(board.squares[Move.unbitpackchangedPosition(move)]);
                if(Move.unbitpackenPassant(move))
                {
                    victim=Board.Pawn;
                }
                if(standPat+value[victim]+229<=alpha)
                {
                    continue;
                }
            }
            if(!inCheck&&Move.unbitpackcapturePosition(move)&&loseMaterial(board,move))
            {
                continue;
            }
            int ownKingSquare=board.kingSquare[mover?0:1];
            int enemyKingSquare=board.kingSquare[mover?1:0];
            board.makeMove(move);
            if((!inCheck||Move.unbitpackenPassant(move))&&leavesKingAttacked(board,move,ownKingSquare,mover,inCheck))
            {
                board.unmakeMove();
                continue;
            }
            legalMoveCount++;
            if(!mightGiveCheck(move,enemyKingSquare))
            {
                setKnownInCheck(individualMovementCount+1,0);
            }
            int score = -quiescence(board,-beta,-alpha,individualMovementCount+1);
            board.unmakeMove();
            if(timesUp)
            {
                return 0;
            }
            if(score>=beta)
            {
                return score;
            }
            if(score>bestScore)
            {
                bestScore=score;
            }
            if(score>alpha)
            {
                alpha=score;
            }
        }
        if(inCheck&&legalMoveCount==0)
        {
            return -checkmate+individualMovementCount;
        }
        return bestScore;
    }
    private static int scoreToTable(int score,int individualmovementcount)
    {
        if(score>checkmate-1000)
        {
            return score+individualmovementcount;
        }
        if(score<-checkmate+1000)
        {
            return score-individualmovementcount;
        }
        return score;
    }
    private static int scorefromTable(int score,int individualmovementcount)
    {
        if(score>checkmate-1000)
        {
            return  score-individualmovementcount;
        }
        if(score<-checkmate+1000)
        {
            return score+individualmovementcount;
        }
        return score;
    }
}
